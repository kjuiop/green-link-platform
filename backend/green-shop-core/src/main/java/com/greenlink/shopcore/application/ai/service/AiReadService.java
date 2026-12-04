package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.EventKind;
import com.greenlink.shopcore.application.ai.dto.EventPage;
import com.greenlink.shopcore.application.ai.dto.EventReadResult;
import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.dto.ReadFailure;
import com.greenlink.shopcore.application.ai.dto.ReadSource;
import com.greenlink.shopcore.application.ai.dto.ReadStatus;
import com.greenlink.shopcore.application.ai.port.AiEventReader;
import com.greenlink.shopcore.application.ai.port.EventPageReader;
import com.greenlink.shopcore.application.ai.port.AiUsageLimiter;
import com.greenlink.shopcore.application.ai.port.EventReadCache;
import com.greenlink.shopcore.application.ai.usecase.AiReadUseCase;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** 외부 호출 동안 DB 커넥션을 잡지 않도록 @Transactional 을 두지 않는다. */
@Service
public class AiReadService implements AiReadUseCase {

    private static final Logger log = LoggerFactory.getLogger(AiReadService.class);

    static final int MAX_TEXT_LENGTH = 2000;
    static final int MAX_PAGE_LENGTH = 8000;
    private static final int MIN_TEXT_BESIDES_LINK = 20;
    private static final int MAX_CANDIDATES = 4;
    private static final int MAX_VENUE = 100;
    private static final int MAX_ADDRESS = 200;
    private static final int MAX_NAME = 50;
    private static final int MAX_LABEL = 100;
    private static final int MAX_EVIDENCE = 200;
    private static final DateTimeFormatter OUTPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\\n\\r\\t]]");
    private static final Pattern MESSAGE_TAG = Pattern.compile("(?i)</?\\s*(message|page)\\s*>");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final ShopBrandRepository brandRepository;
    private final AiCredentialProvider credentialProvider;
    private final AiEventReader reader;
    private final EventPageReader pageReader;
    private final SignupRateLimiter rateLimiter;
    private final EventReadCache cache;
    private final AiUsageLimiter aiUsageLimiter;
    private final Clock clock;

    public AiReadService(ShopBrandRepository brandRepository, AiCredentialProvider credentialProvider,
                         AiEventReader reader, EventPageReader pageReader,
                         SignupRateLimiter rateLimiter, EventReadCache cache, AiUsageLimiter aiUsageLimiter,
                         Clock clock) {
        this.brandRepository = brandRepository;
        this.credentialProvider = credentialProvider;
        this.reader = reader;
        this.pageReader = pageReader;
        this.rateLimiter = rateLimiter;
        this.cache = cache;
        this.aiUsageLimiter = aiUsageLimiter;
        this.clock = clock;
    }

    @Override
    public EventReadResult readEvent(String slug, String rawText, String clientKey, String userKey) {
        acquire(Bucket.AI_READ, clientKey);
        String text = sanitize(rawText);
        ShopBrand brand = brandRepository.findBySlug(slug)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        // 회사 단위 한도는 두지 않는다: 회사가 자기 AI 키로 비용을 직접 부담하고, 남용은 IP 한도로 막는다.

        Long companyId = brand.getCompanyId();
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<String> link = LinkExtractor.first(text);

        // 같은 링크·같은 문구는 다른 고객이 이미 읽었으면 그 결과를 쓴다(AI·페이지 fetch 생략). 회사별로 따로 보관한다.
        String textKey = cacheKey(companyId, "text", collapse(text));
        String linkKey = link.map(url -> cacheKey(companyId, "link", url)).orElse(null);
        Optional<EventReadResult> hit = (linkKey != null ? cache.get(linkKey) : Optional.<EventReadResult>empty())
            .or(() -> cache.get(textKey));
        if (hit.isPresent()) {
            log.info("ai.read companyId={} source={} status={} failure={} cached=true textLength={}", companyId,
                hit.get().source(), hit.get().status(), hit.get().failureReason(), text.length());
            return hit.get();
        }

        Read read;
        if (link.isPresent()) {
            read = readLink(companyId, text, link.get(), now, userKey);
        } else if (!TextEventParser.looksLikeEvent(text)) {
            read = new Read(failed(ReadSource.PARSER).withFailure(ReadFailure.NOT_EVENT), false, false);
        } else {
            read = readText(companyId, text, now, userKey);
        }
        EventReadResult result = read.result();
        // 실패와 AI 없이 임시로 대신한 결과는 저장하지 않는다(다시 시도하면 새로 읽는다).
        if (read.cacheable() && result.status() != ReadStatus.FAILED && result.failureReason() == null) {
            cache.put(read.fromPage() ? linkKey : textKey, result);
        }
        log.info("ai.read companyId={} source={} status={} failure={} cached=false textLength={}", companyId,
            result.source(), result.status(), result.failureReason(), text.length());
        return result;
    }

    /**
     * fromPage: 링크 페이지(파서·AI)에서 읽은 결과면 true → 링크 키로 저장해 앞뒤 말이 달라도 재사용한다.
     * cacheable: AI 가 필요했는데 키가 없거나 장애로 부르지 못해 규칙·파서 결과로 대신했으면 false
     * (AI 복구·키 등록 후 다른 고객이 더 잘 읽을 기회를 막지 않기 위해).
     */
    private record Read(EventReadResult result, boolean fromPage, boolean cacheable) {}

    private static String cacheKey(Long companyId, String kind, String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return companyId + ":" + kind + ":" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 문구: 양식 문구는 규칙으로 읽고 장소·일정이 채워지면 AI 를 부르지 않는다.
     * 부족하면 AI 로 읽되, AI 가 실패하면 규칙으로 읽은 일부라도 돌려준다.
     */
    private Read readText(Long companyId, String text, LocalDateTime now, String userKey) {
        EventReadResult ruled = ruleRead(text, now);
        if (ruled != null && isEnough(ruled)) {
            return new Read(ruled, false, true);
        }
        Optional<CompanyAiSetting> setting = enabledSetting(companyId);
        if (setting.isEmpty()) {
            if (ruled != null && ruled.status() != ReadStatus.FAILED) {
                return new Read(ruled, false, false);
            }
            throw new ShopBusinessException(ShopErrorCode.AI_NOT_CONFIGURED);
        }
        boolean ruledSome = ruled != null && ruled.status() != ReadStatus.FAILED;
        // 사용자 AI 한도를 넘으면 규칙으로 읽은 일부로 대신하고(저장 안 함), 그것도 없으면 한도 초과.
        if (!aiUsageLimiter.tryConsume(userKey)) {
            if (ruledSome) {
                return new Read(ruled, false, false);
            }
            throw new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED);
        }
        EventReadResult result;
        try {
            result = normalize(reader.read(credentials(setting.get()), text, now.toLocalDate()), text, now, ReadSource.TEXT);
        } catch (ShopBusinessException e) {
            // AI 장애(타임아웃·크레딧 부족 등)여도 규칙으로 읽은 일부가 있으면 그것으로 대화를 이어 간다.
            if (ruledSome && e.getErrorCode() == ShopErrorCode.AI_UNAVAILABLE) {
                return new Read(ruled, false, false);
            }
            throw e;
        }
        return new Read(result.status() == ReadStatus.FAILED && ruledSome ? ruled : result, false, true);
    }

    private EventReadResult ruleRead(String text, LocalDateTime now) {
        return TextEventParser.parse(text, now.toLocalDate())
            .map(reading -> normalize(reading, text, now, ReadSource.PARSER))
            .orElse(null);
    }

    /**
     * 링크: 전용 파서로 충분하면 AI 없이 끝낸다. 부족하면 추린 페이지 글을 AI로 읽는다.
     * 링크 경로의 실패는 예외 대신 LINK_UNREADABLE 로 돌려 화면이 문구 붙여넣기·직접 입력으로 안내하게 한다.
     */
    private Read readLink(Long companyId, String text, String url, LocalDateTime now, String userKey) {
        Optional<EventPage> fetched = pageReader.read(url);
        String page = fetched.map(p -> sanitizePage(p.text())).orElse("");
        String grounding = text + "\n" + page;

        EventReadResult parsed = fetched.map(EventPage::parsed)
            .map(reading -> normalize(reading, grounding, now, ReadSource.PARSER))
            .orElse(null);
        if (parsed != null && isEnough(parsed)) {
            return new Read(parsed, true, true);
        }

        // 링크는 못 읽었지만 부고 문구를 같이 붙여넣은 경우: 문구를 규칙으로 먼저 읽는다.
        boolean textBesides = page.isEmpty() && hasTextBesides(text, url);
        EventReadResult ruled = textBesides ? ruleRead(text, now) : null;
        if (ruled != null && isEnough(ruled)) {
            return new Read(ruled, false, true);
        }

        // 키는 AI 를 실제로 부를 때만 복호화한다.
        Optional<CompanyAiSetting> setting = enabledSetting(companyId);
        EventReadResult result = null;
        boolean resultFromPage = false;
        boolean needsAi = setting.isPresent() && (!page.isEmpty()
            || (textBesides && TextEventParser.looksLikeEvent(text.replace(url, ""))));
        // 사용자 AI 한도를 넘으면 AI 없이 파서·규칙 결과로 대신한다(저장 안 함). 그것도 없으면 아래에서 한도 초과.
        boolean limited = needsAi && !aiUsageLimiter.tryConsume(userKey);
        if (!limited && setting.isPresent() && !page.isEmpty()) {
            result = normalize(reader.readPage(credentials(setting.get()), text, page, now.toLocalDate()), grounding, now,
                ReadSource.AI);
            resultFromPage = true;
        } else if (!limited && setting.isPresent() && textBesides
            && TextEventParser.looksLikeEvent(text.replace(url, ""))) {
            result = normalize(reader.read(credentials(setting.get()), text, now.toLocalDate()), text, now, ReadSource.TEXT);
        }

        if (result != null && result.status() != ReadStatus.FAILED) {
            return new Read(result, resultFromPage, true);
        }
        // AI 키가 없거나 한도로 AI 를 못 부르고 파서·규칙 일부로 대신한 결과는 저장하지 않는다.
        boolean aiTried = setting.isPresent() && !limited;
        if (parsed != null && parsed.status() != ReadStatus.FAILED) {
            return new Read(parsed, true, aiTried);
        }
        if (ruled != null && ruled.status() != ReadStatus.FAILED) {
            return new Read(ruled, false, aiTried);
        }
        if (limited) {
            throw new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED);
        }
        // AI 를 부르지 않은 실패는 AI 로 표시하지 않는다(비용·장애 분석 시 혼동 방지).
        return new Read((result != null ? result : failed(ReadSource.PARSER)).withFailure(ReadFailure.LINK_UNREADABLE),
            false, false);
    }

    private static boolean hasTextBesides(String text, String url) {
        return collapse(text.replace(url, "")).length() >= MIN_TEXT_BESIDES_LINK;
    }

    /** 장소와 일정(단일 일시 또는 후보)이 있으면 대화로 나머지를 채울 수 있어 AI 를 부르지 않는다. */
    private static boolean isEnough(EventReadResult r) {
        return !r.venueName().isEmpty() && (!r.scheduledAt().isEmpty() || !r.scheduleCandidates().isEmpty());
    }

    private Optional<CompanyAiSetting> enabledSetting(Long companyId) {
        return credentialProvider.enabledSetting(companyId);
    }

    private AiCredentials credentials(CompanyAiSetting setting) {
        return credentialProvider.credentials(setting);
    }

    private static EventReadResult failed(ReadSource source) {
        return new EventReadResult(ReadStatus.FAILED, EventKind.OTHER, "", "", "", "", "", List.of(), Map.of(),
            List.of("venueName", "address", "scheduledAt", "targetName"), source, null);
    }

    private void acquire(Bucket bucket, String key) {
        if (!rateLimiter.tryAcquire(bucket, key)) {
            throw new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED);
        }
    }

    private static String sanitize(String rawText) {
        if (rawText == null) {
            throw new ShopBusinessException(ShopErrorCode.AI_INPUT_INVALID);
        }
        String text = stripMessageTags(CONTROL_CHARS.matcher(rawText).replaceAll("")).trim();
        if (text.isEmpty() || text.length() > MAX_TEXT_LENGTH) {
            throw new ShopBusinessException(ShopErrorCode.AI_INPUT_INVALID);
        }
        return text;
    }

    private static String sanitizePage(String rawPage) {
        if (rawPage == null) {
            return "";
        }
        String page = stripMessageTags(CONTROL_CHARS.matcher(rawPage).replaceAll("")).trim();
        return page.length() > MAX_PAGE_LENGTH ? page.substring(0, MAX_PAGE_LENGTH) : page;
    }

    private static String stripMessageTags(String value) {
        String current = value;
        String stripped = MESSAGE_TAG.matcher(current).replaceAll("");
        while (!stripped.equals(current)) {
            current = stripped;
            stripped = MESSAGE_TAG.matcher(current).replaceAll("");
        }
        return stripped;
    }

    EventReadResult normalize(EventReading raw, String text, LocalDateTime now, ReadSource source) {
        if (raw == null) {
            return failed(source);
        }
        String normalizedText = collapse(text);
        EventKind kind = EventKind.parse(raw.kind());
        String venue = clip(raw.venueName(), MAX_VENUE);
        // 종류를 못 정했으면 장소 이름으로 추정한다(예: "신도림 라마다호텔 예식장" → 결혼식)
        if (kind == EventKind.OTHER) {
            kind = EventKind.fromVenue(venue);
        }
        String address = clip(raw.address(), MAX_ADDRESS);
        String scheduledAt = parseSchedule(raw.scheduledAt(), now);
        String target = clip(raw.targetName(), MAX_NAME);
        String host = clip(raw.hostName(), MAX_NAME);

        List<EventReadResult.Candidate> candidates = new ArrayList<>();
        if (raw.scheduleCandidates() != null) {
            for (EventReading.Candidate c : raw.scheduleCandidates()) {
                if (candidates.size() >= MAX_CANDIDATES) {
                    break;
                }
                String value = c == null ? "" : parseSchedule(c.value(), now);
                String label = c == null ? "" : clip(c.label(), MAX_LABEL);
                if (value.isEmpty() || label.isEmpty()) {
                    continue;
                }
                candidates.add(new EventReadResult.Candidate(label, value, groundedEvidence(c.evidence(), normalizedText)));
            }
        }

        Map<String, String> evidence = new LinkedHashMap<>();
        Map<String, String> rawEvidence = raw.evidence() == null ? Map.of() : raw.evidence();
        putEvidence(evidence, "venueName", venue, rawEvidence, normalizedText);
        putEvidence(evidence, "scheduledAt", scheduledAt, rawEvidence, normalizedText);
        putEvidence(evidence, "targetName", target, rawEvidence, normalizedText);

        List<String> missing = new ArrayList<>();
        if (venue.isEmpty()) missing.add("venueName");
        if (address.isEmpty()) missing.add("address");
        if (scheduledAt.isEmpty()) missing.add("scheduledAt");
        if (target.isEmpty()) missing.add("targetName");

        boolean nothing = venue.isEmpty() && address.isEmpty() && scheduledAt.isEmpty() && target.isEmpty()
            && host.isEmpty() && candidates.isEmpty();
        ReadStatus status = nothing ? ReadStatus.FAILED
            : (!venue.isEmpty() && !scheduledAt.isEmpty()) ? ReadStatus.READ : ReadStatus.PARTIAL;
        return new EventReadResult(status, kind, venue, address, scheduledAt, target, host, candidates, evidence, missing,
            source, null);
    }

    private static void putEvidence(Map<String, String> out, String key, String fieldValue,
                                    Map<String, String> rawEvidence, String normalizedText) {
        if (fieldValue.isEmpty()) {
            return;
        }
        String grounded = groundedEvidence(rawEvidence.get(key), normalizedText);
        if (!grounded.isEmpty()) {
            out.put(key, grounded);
        }
    }

    private static String groundedEvidence(String evidence, String normalizedText) {
        String e = clip(evidence, MAX_EVIDENCE);
        String normalized = collapse(e);
        return !normalized.isEmpty() && normalizedText.contains(normalized) ? e : "";
    }

    private static String parseSchedule(String value, LocalDateTime now) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            LocalDateTime parsed = LocalDateTime.parse(value.trim());
            if (parsed.isBefore(now.minusDays(1)) || parsed.isAfter(now.plusYears(1))) {
                return "";
            }
            return parsed.format(OUTPUT);
        } catch (DateTimeParseException e) {
            return "";
        }
    }

    private static String clip(String value, int max) {
        if (value == null) {
            return "";
        }
        String cleaned = CONTROL_CHARS.matcher(value).replaceAll("").trim();
        return cleaned.length() > max ? cleaned.substring(0, max).trim() : cleaned;
    }

    private static String collapse(String value) {
        return WHITESPACE.matcher(value).replaceAll(" ").trim();
    }
}

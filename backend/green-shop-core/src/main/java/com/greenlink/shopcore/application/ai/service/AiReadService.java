package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.EventKind;
import com.greenlink.shopcore.application.ai.dto.EventPage;
import com.greenlink.shopcore.application.ai.dto.EventReadResult;
import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.dto.ImageReading;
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
import java.util.Base64;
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
    /** 브라우저에서 긴 변 1568px·JPEG 로 줄여 보내면 보통 1MB 미만. 원본이 그대로 와도 이 이상은 받지 않는다. */
    public static final int MAX_IMAGE_BYTES = 3 * 1024 * 1024;
    static final int MAX_IMAGE_BASE64_LENGTH = (MAX_IMAGE_BYTES + 2) / 3 * 4;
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
     * 캡처 이미지: 규칙·파서로 읽을 수 없어 항상 AI 로 읽는다. 같은 캡처(+같은 문구)는 회사별로 결과를 재사용한다
     * (단톡방에서 같은 캡처가 돈다). 근거는 AI 가 옮겨 적은 글(transcript)과 함께 보낸 문구에 있는 것만 남긴다.
     * 이미지는 어디에도 저장하지 않는다.
     */
    @Override
    public EventReadResult readEventImage(String slug, String imageBase64, String rawText, String clientKey,
                                          String userKey) {
        acquire(Bucket.AI_READ, clientKey);
        byte[] image = decodeImage(imageBase64);
        String mediaType = mediaTypeOf(image);
        String text = sanitizeOptional(rawText);
        ShopBrand brand = brandRepository.findBySlug(slug)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));

        Long companyId = brand.getCompanyId();
        String key = companyId + ":image:" + sha256Hex(image, collapse(text));
        Optional<EventReadResult> hit = cache.get(key);
        if (hit.isPresent()) {
            log.info("ai.read companyId={} source={} status={} failure={} cached=true imageBytes={}", companyId,
                hit.get().source(), hit.get().status(), hit.get().failureReason(), image.length);
            return hit.get();
        }

        CompanyAiSetting setting = enabledSetting(companyId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.AI_NOT_CONFIGURED));
        if (!aiUsageLimiter.tryConsume(userKey)) {
            throw new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        ImageReading read = reader.readImage(credentials(setting), mediaType,
            Base64.getEncoder().encodeToString(image), text, now.toLocalDate());
        String transcript = read == null ? "" : sanitizePage(read.transcript());
        EventReadResult result = normalize(read == null ? null : withValueEvidence(read.reading()),
            transcript + "\n" + text, now, ReadSource.IMAGE);
        if (result.status() == ReadStatus.FAILED) {
            // 부고·청첩이 아닌 사진: 다시 보내면 새로 읽도록 저장하지 않는다.
            result = result.withFailure(ReadFailure.NOT_EVENT);
        } else {
            cache.put(key, result);
        }
        log.info("ai.read companyId={} source={} status={} failure={} cached=false imageBytes={}", companyId,
            result.source(), result.status(), result.failureReason(), image.length);
        return result;
    }

    /**
     * 이미지 읽기에서 AI 가 근거 칸을 가끔 비운다. 장소·이름은 값 자체가 원문 그대로인 경우가 많아 근거 후보로 넣는다.
     * normalize 가 원문(transcript·문구)에 그대로 있는 것만 남기므로 없는 값은 근거가 되지 않는다.
     * 일시는 ISO 형식이라 원문과 달라 보강하지 않는다.
     */
    private static EventReading withValueEvidence(EventReading r) {
        if (r == null) {
            return null;
        }
        Map<String, String> evidence = new LinkedHashMap<>(r.evidence() == null ? Map.of() : r.evidence());
        putIfBlank(evidence, "venueName", r.venueName());
        putIfBlank(evidence, "targetName", r.targetName());
        return new EventReading(r.kind(), r.venueName(), r.address(), r.scheduledAt(), r.targetName(), r.hostName(),
            r.scheduleCandidates(), evidence);
    }

    private static void putIfBlank(Map<String, String> evidence, String key, String value) {
        String current = evidence.get(key);
        if ((current == null || current.isBlank()) && value != null && !value.isBlank()) {
            evidence.put(key, value);
        }
    }

    /** base64 를 풀어 크기를 확인한다. data URL 접두사는 받지 않는다(wreath 가 순수 base64 를 보낸다). */
    private static byte[] decodeImage(String imageBase64) {
        if (imageBase64 == null || imageBase64.isEmpty() || imageBase64.length() > MAX_IMAGE_BASE64_LENGTH) {
            throw new ShopBusinessException(ShopErrorCode.AI_IMAGE_INVALID);
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(imageBase64);
            if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
                throw new ShopBusinessException(ShopErrorCode.AI_IMAGE_INVALID);
            }
            return bytes;
        } catch (IllegalArgumentException e) {
            throw new ShopBusinessException(ShopErrorCode.AI_IMAGE_INVALID);
        }
    }

    /** 파일 앞부분(시그니처)으로 형식을 정한다. 확장자·클라이언트가 보낸 형식은 믿지 않는다. */
    public static String mediaTypeOf(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
            && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        throw new ShopBusinessException(ShopErrorCode.AI_IMAGE_INVALID);
    }

    /** 이미지와 함께 보낸 문구: 없어도 된다. 있으면 문구 읽기와 같은 정리·길이 제한을 둔다. */
    private static String sanitizeOptional(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        return sanitize(rawText);
    }

    private static String sha256Hex(byte[] image, String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(image);
            digest.update((byte) 0);
            digest.update(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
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

        // 일정이 하나뿐인데 후보에만 넣은 경우(AI 가 종종 그런다): 읽은 일정으로 올리고 근거도 후보 근거로
        String promotedEvidence = "";
        if (scheduledAt.isEmpty() && candidates.size() == 1) {
            EventReadResult.Candidate only = candidates.getFirst();
            scheduledAt = only.value();
            promotedEvidence = only.evidence() == null ? "" : only.evidence();
            candidates = new ArrayList<>();
        }

        Map<String, String> evidence = new LinkedHashMap<>();
        Map<String, String> rawEvidence = raw.evidence() == null ? Map.of() : raw.evidence();
        putEvidence(evidence, "venueName", venue, rawEvidence, normalizedText);
        putEvidence(evidence, "scheduledAt", scheduledAt, rawEvidence, normalizedText);
        if (!promotedEvidence.isEmpty()) {
            evidence.put("scheduledAt", promotedEvidence);
        }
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

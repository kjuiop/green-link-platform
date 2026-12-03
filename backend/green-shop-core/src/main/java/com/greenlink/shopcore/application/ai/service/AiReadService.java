package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.EventKind;
import com.greenlink.shopcore.application.ai.dto.EventReadResult;
import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.dto.ReadStatus;
import com.greenlink.shopcore.application.ai.port.AiEventReader;
import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.application.ai.usecase.AiReadUseCase;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import com.greenlink.shopcore.domain.ai.port.CompanyAiSettingRepository;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 외부 호출 동안 DB 커넥션을 잡지 않도록 @Transactional 을 두지 않는다. */
@Service
public class AiReadService implements AiReadUseCase {

    private static final Logger log = LoggerFactory.getLogger(AiReadService.class);

    static final int MAX_TEXT_LENGTH = 2000;
    private static final int MAX_CANDIDATES = 4;
    private static final int MAX_VENUE = 100;
    private static final int MAX_ADDRESS = 200;
    private static final int MAX_NAME = 50;
    private static final int MAX_LABEL = 100;
    private static final int MAX_EVIDENCE = 200;
    private static final DateTimeFormatter OUTPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\\n\\r\\t]]");
    private static final Pattern MESSAGE_TAG = Pattern.compile("(?i)</?\\s*message\\s*>");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final ShopBrandRepository brandRepository;
    private final CompanyAiSettingRepository settingRepository;
    private final SecretCipher cipher;
    private final AiEventReader reader;
    private final SignupRateLimiter rateLimiter;
    private final Clock clock;
    private final String defaultModel;

    public AiReadService(ShopBrandRepository brandRepository, CompanyAiSettingRepository settingRepository,
                         SecretCipher cipher, AiEventReader reader, SignupRateLimiter rateLimiter, Clock clock,
                         @Value("${shop.ai.default-model:claude-haiku-4-5-20251001}") String defaultModel) {
        this.brandRepository = brandRepository;
        this.settingRepository = settingRepository;
        this.cipher = cipher;
        this.reader = reader;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.defaultModel = defaultModel;
    }

    @Override
    public EventReadResult readEvent(String slug, String rawText, String clientKey) {
        acquire(Bucket.AI_READ, clientKey);
        String text = sanitize(rawText);
        ShopBrand brand = brandRepository.findBySlug(slug)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        acquire(Bucket.AI_READ_COMPANY, String.valueOf(brand.getCompanyId()));
        CompanyAiSetting setting = settingRepository.findByCompanyId(brand.getCompanyId())
            .filter(CompanyAiSetting::isEnabled)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.AI_NOT_CONFIGURED));
        AiCredentials credentials = new AiCredentials(brand.getCompanyId(), setting.getProvider(), cipher.decrypt(setting.getEncryptedKey()),
            setting.getModel() != null ? setting.getModel() : defaultModel);

        LocalDateTime now = LocalDateTime.now(clock);
        EventReading raw = reader.read(credentials, text, now.toLocalDate());
        EventReadResult result = normalize(raw, text, now);
        log.info("ai.read companyId={} status={} textLength={}", brand.getCompanyId(), result.status(), text.length());
        return result;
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

    private static String stripMessageTags(String value) {
        String current = value;
        String stripped = MESSAGE_TAG.matcher(current).replaceAll("");
        while (!stripped.equals(current)) {
            current = stripped;
            stripped = MESSAGE_TAG.matcher(current).replaceAll("");
        }
        return stripped;
    }

    EventReadResult normalize(EventReading raw, String text, LocalDateTime now) {
        if (raw == null) {
            return new EventReadResult(ReadStatus.FAILED, EventKind.OTHER, "", "", "", "", "", List.of(), Map.of(),
                List.of("venueName", "address", "scheduledAt", "targetName"));
        }
        String normalizedText = collapse(text);
        EventKind kind = EventKind.parse(raw.kind());
        String venue = clip(raw.venueName(), MAX_VENUE);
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
        return new EventReadResult(status, kind, venue, address, scheduledAt, target, host, candidates, evidence, missing);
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

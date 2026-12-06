package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.ai.dto.InterpretCommand;
import com.greenlink.shopcore.application.ai.dto.InterpretKind;
import com.greenlink.shopcore.application.ai.dto.InterpretResult;
import com.greenlink.shopcore.application.ai.dto.PreferenceInterpretation;
import com.greenlink.shopcore.application.ai.dto.ScheduleInterpretation;
import com.greenlink.shopcore.application.ai.port.AiTextInterpreter;
import com.greenlink.shopcore.application.ai.port.AiUsageLimiter;
import com.greenlink.shopcore.application.ai.support.AiInputs;
import com.greenlink.shopcore.application.ai.usecase.AiInterpretUseCase;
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

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * wreath 채팅에서 규칙이 못 읽은 답변 한 문장을 AI 로 해석한다. 대화 기록은 보내지 않는다.
 * 외부 호출 동안 DB 커넥션을 잡지 않도록 @Transactional 을 두지 않는다.
 */
@Service
public class AiInterpretService implements AiInterpretUseCase {

    private static final Logger log = LoggerFactory.getLogger(AiInterpretService.class);

    static final int MAX_TEXT_LENGTH = 300;
    static final int MAX_KNOWN_SCHEDULES = 4;
    static final int MAX_KNOWN_LENGTH = 100;
    private static final int MAX_EVIDENCE = 100;
    private static final int MAX_PRIORITIES = 3;
    private static final long MIN_BUDGET = 10_000L;
    private static final long MAX_BUDGET = 10_000_000L;
    private static final Set<String> PRIORITIES = Set.of("PRICE", "ON_TIME", "ACCURACY", "FAST_ACCEPT", "URGENT");
    private static final Set<String> CATEGORIES = Set.of("MEMORIAL", "ANNIVERSARY", "RICE_WREATH", "FLOWER", "ALL");
    private static final Set<String> CHOOSE = Set.of("TOP", "CHEAPER", "FASTER", "QUICKER");
    private static final Set<String> EVENT_KINDS = Set.of("FUNERAL", "WEDDING", "OTHER");
    private static final DateTimeFormatter OUTPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final ShopBrandRepository brandRepository;
    private final AiCredentialProvider credentialProvider;
    private final AiTextInterpreter interpreter;
    private final SignupRateLimiter rateLimiter;
    private final AiUsageLimiter aiUsageLimiter;
    private final Clock clock;

    public AiInterpretService(ShopBrandRepository brandRepository, AiCredentialProvider credentialProvider,
                              AiTextInterpreter interpreter, SignupRateLimiter rateLimiter,
                              AiUsageLimiter aiUsageLimiter, Clock clock) {
        this.brandRepository = brandRepository;
        this.credentialProvider = credentialProvider;
        this.interpreter = interpreter;
        this.rateLimiter = rateLimiter;
        this.aiUsageLimiter = aiUsageLimiter;
        this.clock = clock;
    }

    @Override
    public InterpretResult interpret(String slug, InterpretCommand command, String clientKey, String userKey) {
        if (!rateLimiter.tryAcquire(Bucket.AI_INTERPRET, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED);
        }
        if (command == null || command.kind() == null) {
            throw new ShopBusinessException(ShopErrorCode.AI_INPUT_INVALID);
        }
        String text = AiInputs.clean(command.text());
        if (text.isEmpty() || text.length() > MAX_TEXT_LENGTH) {
            throw new ShopBusinessException(ShopErrorCode.AI_INPUT_INVALID);
        }
        ShopBrand brand = brandRepository.findBySlug(slug)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
        CompanyAiSetting setting = credentialProvider.enabledSetting(brand.getCompanyId())
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.AI_NOT_CONFIGURED));
        if (!aiUsageLimiter.tryConsume(userKey)) {
            throw new ShopBusinessException(ShopErrorCode.AI_RATE_LIMITED);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        InterpretResult result = command.kind() == InterpretKind.SCHEDULE
            ? schedule(interpreter.schedule(credentialProvider.credentials(setting), text, eventKind(command.eventKind()),
                knownSchedules(command.knownSchedules()), now.toLocalDate()), text, now)
            : preference(interpreter.preference(credentialProvider.credentials(setting), text));
        // 고객 원문은 남기지 않는다.
        log.info("ai.interpret companyId={} kind={} understood={} textLength={}", brand.getCompanyId(), result.kind(),
            result.understood(), text.length());
        return result;
    }

    private static String eventKind(String value) {
        String upper = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        return EVENT_KINDS.contains(upper) ? upper : "OTHER";
    }

    private static List<String> knownSchedules(List<String> values) {
        List<String> out = new ArrayList<>();
        if (values == null) {
            return out;
        }
        for (String value : values) {
            if (out.size() >= MAX_KNOWN_SCHEDULES) {
                break;
            }
            String cleaned = AiInputs.clean(value);
            if (!cleaned.isEmpty()) {
                out.add(cleaned.length() > MAX_KNOWN_LENGTH ? cleaned.substring(0, MAX_KNOWN_LENGTH) : cleaned);
            }
        }
        return out;
    }

    static InterpretResult schedule(ScheduleInterpretation raw, String text, LocalDateTime now) {
        if (raw == null) {
            return InterpretResult.schedule("", "");
        }
        String at = validSchedule(raw.scheduledAt(), now);
        String evidence = at.isEmpty() ? "" : groundedEvidence(raw.evidence(), text);
        return InterpretResult.schedule(at, evidence);
    }

    static InterpretResult preference(PreferenceInterpretation raw) {
        if (raw == null) {
            return InterpretResult.preference(List.of(), null, null, false, false, null);
        }
        List<String> priorities = new ArrayList<>();
        if (raw.priorities() != null) {
            for (String p : raw.priorities()) {
                String key = upper(p);
                if (PRIORITIES.contains(key) && !priorities.contains(key) && priorities.size() < MAX_PRIORITIES) {
                    priorities.add(key);
                }
            }
        }
        Long budget = raw.budget() != null && raw.budget() >= MIN_BUDGET && raw.budget() <= MAX_BUDGET ? raw.budget() : null;
        String category = CATEGORIES.contains(upper(raw.category())) ? upper(raw.category()) : null;
        String choose = CHOOSE.contains(upper(raw.choose())) ? upper(raw.choose()) : null;
        return InterpretResult.preference(List.copyOf(priorities), budget, category, Boolean.TRUE.equals(raw.next()),
            Boolean.TRUE.equals(raw.reset()), choose);
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    /** 일시를 잘못 읽으면 배송 사고라 형식·범위(오늘-1일 ~ +1년)를 벗어나면 버리고 되묻게 한다. */
    private static String validSchedule(String value, LocalDateTime now) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            LocalDateTime at = LocalDateTime.parse(value.trim());
            return at.isBefore(now.minusDays(1)) || at.isAfter(now.plusYears(1)) ? "" : at.format(OUTPUT);
        } catch (DateTimeParseException e) {
            return "";
        }
    }

    private static String groundedEvidence(String evidence, String text) {
        if (evidence == null) {
            return "";
        }
        String e = evidence.trim();
        if (e.length() > MAX_EVIDENCE) {
            e = e.substring(0, MAX_EVIDENCE).trim();
        }
        String normalized = WHITESPACE.matcher(e).replaceAll(" ");
        return !normalized.isEmpty() && WHITESPACE.matcher(text).replaceAll(" ").contains(normalized) ? e : "";
    }
}

package com.greenlink.shopcore.application.phoneverification.service;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.phoneverification.dto.PhoneVerificationConfirmed;
import com.greenlink.shopcore.application.phoneverification.port.VerificationSmsSender;
import com.greenlink.shopcore.application.phoneverification.usecase.PhoneVerificationUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification;
import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification.Rejection;
import com.greenlink.shopcore.domain.phoneverification.port.PhoneVerificationRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * shop 고객 휴대폰 인증. 문자 발송(외부 호출) 동안 DB 커넥션을 잡지 않도록 @Transactional 을 두지 않고,
 * 저장은 저장소 호출마다 따로 반영한다. 틀린 횟수가 오류 응답과 함께 되돌아가지 않게 하는 이유이기도 하다.
 * 시도 횟수·인증·소진은 조건부 갱신(결과 건수)으로 판단해 동시 요청에도 한 번만 통과한다.
 */
@Service
public class PhoneVerificationService implements PhoneVerificationUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(PhoneVerificationService.class);

    static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);
    static final int DAILY_LIMIT = 10;
    /** 문자 머리말 [브랜드] 최대 길이(온우림도 같은 한도로 검증) */
    static final int BRAND_NAME_MAX = 20;
    private static final Pattern PHONE = Pattern.compile("^01\\d{8,9}$");
    private static final Pattern NON_DIGIT = Pattern.compile("\\D");

    private final ShopBrandRepository brandRepository;
    private final PhoneVerificationRepository verificationRepository;
    private final VerificationSmsSender smsSender;
    private final SignupRateLimiter rateLimiter;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public PhoneVerificationService(ShopBrandRepository brandRepository,
                                    PhoneVerificationRepository verificationRepository,
                                    VerificationSmsSender smsSender, SignupRateLimiter rateLimiter, Clock clock) {
        this.brandRepository = brandRepository;
        this.verificationRepository = verificationRepository;
        this.smsSender = smsSender;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @Override
    public void send(String slug, String rawPhone, String clientKey) {
        ShopBrand brand = findBrand(slug);
        String phone = normalizePhone(rawPhone);
        if (!rateLimiter.tryAcquire(Bucket.PHONE_VERIFY_SEND, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFY_RATE_LIMITED);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        verificationRepository.findLatest(brand.getId(), phone)
            .filter(latest -> latest.getCreatedAt().isAfter(now.minus(RESEND_INTERVAL)))
            .ifPresent(latest -> { throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFY_TOO_SOON); });
        if (verificationRepository.countIssuedSince(brand.getId(), phone, now.minusDays(1)) >= DAILY_LIMIT) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFY_DAILY_LIMIT);
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        PhoneVerification saved = verificationRepository.save(
            PhoneVerification.issue(brand.getId(), phone, code, randomHex(16), now));
        try {
            smsSender.send(senderName(brand), phone, code);
        } catch (RuntimeException e) {
            LOG.warn("[휴대폰 인증 문자 발송 실패] brandId={} reason={}", brand.getId(), e.getMessage());
            // 받지 못한 번호로 1분·하루 한도가 줄지 않게 지운다
            verificationRepository.delete(saved.getId());
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFY_SEND_FAILED);
        }
    }

    @Override
    public PhoneVerificationConfirmed confirm(String slug, String rawPhone, String code, String clientKey) {
        ShopBrand brand = findBrand(slug);
        String phone = normalizePhone(rawPhone);
        if (!rateLimiter.tryAcquire(Bucket.PHONE_VERIFY_CONFIRM, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFY_RATE_LIMITED);
        }
        PhoneVerification verification = verificationRepository.findLatest(brand.getId(), phone)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.PHONE_CODE_INVALID));
        LocalDateTime now = LocalDateTime.now(clock);
        Rejection rejection = verification.precheck(now);
        if (rejection != null) {
            throw new ShopBusinessException(errorOf(rejection));
        }
        // 비교 전에 시도 1회를 DB 에서 차지한다. 동시 요청이 와도 한 건당 5회를 넘지 못한다
        if (!verificationRepository.claimAttempt(verification.getId(), PhoneVerification.MAX_ATTEMPTS)) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_CODE_ATTEMPTS_EXCEEDED);
        }
        if (!verification.matches(code == null ? null : code.trim())) {
            boolean lastAttempt = verification.getAttempts() + 1 >= PhoneVerification.MAX_ATTEMPTS;
            throw new ShopBusinessException(lastAttempt
                ? ShopErrorCode.PHONE_CODE_ATTEMPTS_EXCEEDED : ShopErrorCode.PHONE_CODE_INVALID);
        }
        String token = randomToken();
        // 맞는 번호로 동시에 확인해도 토큰은 하나만 발급된다
        if (!verificationRepository.markVerified(verification.getId(), PhoneVerification.sha256(token),
                now.plus(PhoneVerification.TOKEN_TTL), now)) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        }
        return new PhoneVerificationConfirmed(token, PhoneVerification.TOKEN_TTL.toSeconds());
    }

    @Override
    public void consume(Long brandId, String phone, String verificationToken) {
        LocalDateTime now = LocalDateTime.now(clock);
        PhoneVerification verification = usable(brandId, phone, verificationToken, now);
        // 같은 토큰으로 동시에 와도 한 번만 통과
        if (!verificationRepository.markConsumed(verification.getId(), now)) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        }
    }

    @Override
    public void requireValid(Long brandId, String phone, String verificationToken) {
        usable(brandId, phone, verificationToken, LocalDateTime.now(clock));
    }

    private PhoneVerification usable(Long brandId, String phone, String verificationToken, LocalDateTime now) {
        if (verificationToken == null || verificationToken.isBlank()) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED);
        }
        return verificationRepository.findByTokenHash(PhoneVerification.sha256(verificationToken))
            .filter(v -> v.canConsume(brandId, phone, now))
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.PHONE_VERIFICATION_REQUIRED));
    }

    private static ShopErrorCode errorOf(Rejection rejection) {
        return switch (rejection) {
            case EXPIRED -> ShopErrorCode.PHONE_CODE_EXPIRED;
            case ATTEMPTS_EXCEEDED -> ShopErrorCode.PHONE_CODE_ATTEMPTS_EXCEEDED;
            // 이미 인증한 건이면 새 번호를 받아 다시 인증한다(토큰을 다시 주지 않는다)
            case ALREADY_CONFIRMED -> ShopErrorCode.PHONE_VERIFICATION_REQUIRED;
        };
    }

    private ShopBrand findBrand(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        return brandRepository.findBySlug(normalized)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
    }

    static String normalizePhone(String raw) {
        String digits = raw == null ? "" : NON_DIGIT.matcher(raw).replaceAll("");
        if (!PHONE.matcher(digits).matches()) {
            throw new ShopBusinessException(ShopErrorCode.PHONE_INVALID);
        }
        return digits;
    }

    /** 문자 머리말에 쓸 브랜드 이름. 대괄호·줄바꿈을 빼고 20자로 자른다. */
    static String senderName(ShopBrand brand) {
        String name = brand.getName() == null ? "" : brand.getName().replaceAll("[\\[\\]\\r\\n]", "").strip();
        return name.length() > BRAND_NAME_MAX ? name.substring(0, BRAND_NAME_MAX).strip() : name;
    }

    private String randomHex(int bytes) {
        byte[] buf = new byte[bytes];
        random.nextBytes(buf);
        return HexFormat.of().formatHex(buf);
    }

    private String randomToken() {
        byte[] buf = new byte[32];
        random.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }
}

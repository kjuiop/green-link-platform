package com.greenlink.shopcore.domain.phoneverification.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * shop 고객 휴대폰 인증 한 건. 인증번호·인증 토큰은 원문을 저장하지 않고 해시만 둔다.
 * 흐름: 발급(3분) → 확인(5회까지) → 인증 토큰(10분, 1회용) → 가입 등에서 소진.
 * 발급 후 바뀌는 값(시도 횟수·인증·소진)은 저장소의 조건부 갱신으로만 바꾼다(동시 요청 대비).
 */
public class PhoneVerification {

    public static final Duration CODE_TTL = Duration.ofMinutes(3);
    public static final Duration TOKEN_TTL = Duration.ofMinutes(10);
    public static final int MAX_ATTEMPTS = 5;

    public enum Rejection { EXPIRED, ATTEMPTS_EXCEEDED, ALREADY_CONFIRMED }

    private Long id;
    private Long brandId;
    private String phone;
    private String codeSalt;
    private String codeHash;
    private LocalDateTime expiresAt;
    private int attempts;
    private LocalDateTime verifiedAt;
    private String tokenHash;
    private LocalDateTime tokenExpiresAt;
    private LocalDateTime consumedAt;
    private LocalDateTime createdAt;

    private PhoneVerification() {}

    /** phone 은 숫자만, salt 는 건마다 새 난수(같은 번호가 같은 해시가 되지 않게). */
    public static PhoneVerification issue(Long brandId, String phone, String code, String salt, LocalDateTime now) {
        PhoneVerification v = new PhoneVerification();
        v.brandId = brandId;
        v.phone = phone;
        v.codeSalt = salt;
        v.codeHash = sha256(salt + ":" + code);
        v.expiresAt = now.plus(CODE_TTL);
        v.createdAt = now;
        return v;
    }

    @SuppressWarnings("java:S107")
    public static PhoneVerification restore(Long id, Long brandId, String phone, String codeSalt, String codeHash,
                                            LocalDateTime expiresAt, int attempts, LocalDateTime verifiedAt,
                                            String tokenHash, LocalDateTime tokenExpiresAt, LocalDateTime consumedAt,
                                            LocalDateTime createdAt) {
        PhoneVerification v = new PhoneVerification();
        v.id = id;
        v.brandId = brandId;
        v.phone = phone;
        v.codeSalt = codeSalt;
        v.codeHash = codeHash;
        v.expiresAt = expiresAt;
        v.attempts = attempts;
        v.verifiedAt = verifiedAt;
        v.tokenHash = tokenHash;
        v.tokenExpiresAt = tokenExpiresAt;
        v.consumedAt = consumedAt;
        v.createdAt = createdAt;
        return v;
    }

    /**
     * 인증번호를 비교하기 전에 이 건을 아직 쓸 수 있는지. 쓸 수 있으면 null.
     * 시도 횟수 증가·인증 완료는 동시 요청에도 맞도록 저장소의 조건부 갱신으로 한다.
     */
    public Rejection precheck(LocalDateTime now) {
        if (verifiedAt != null) {
            return Rejection.ALREADY_CONFIRMED;
        }
        if (attempts >= MAX_ATTEMPTS) {
            return Rejection.ATTEMPTS_EXCEEDED;
        }
        if (!now.isBefore(expiresAt)) {
            return Rejection.EXPIRED;
        }
        return null;
    }

    public boolean matches(String code) {
        return code != null && MessageDigest.isEqual(
            sha256(codeSalt + ":" + code).getBytes(StandardCharsets.UTF_8),
            codeHash.getBytes(StandardCharsets.UTF_8));
    }

    /** 이 인증 토큰을 이 브랜드·번호에 아직 쓸 수 있는지. */
    public boolean canConsume(Long brandId, String phone, LocalDateTime now) {
        return verifiedAt != null && consumedAt == null
            && this.brandId.equals(brandId) && this.phone.equals(phone)
            && tokenExpiresAt != null && now.isBefore(tokenExpiresAt);
    }

    public static String sha256(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public String getPhone() { return phone; }
    public String getCodeSalt() { return codeSalt; }
    public String getCodeHash() { return codeHash; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public int getAttempts() { return attempts; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public String getTokenHash() { return tokenHash; }
    public LocalDateTime getTokenExpiresAt() { return tokenExpiresAt; }
    public LocalDateTime getConsumedAt() { return consumedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

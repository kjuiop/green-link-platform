package com.greenlink.shopcore.domain.customer.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 회원 계정. 일반 가입은 아이디·비밀번호 해시, 카카오 간편로그인은 카카오 회원번호로 로그인한다(둘 다 있을 수 있음).
 * 선택 정보는 선택 정보 수집에 동의했을 때만 있다.
 */
public class MemberAccount {

    public static final int MAX_LOGIN_FAILURES = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(10);

    private final String loginId;
    private String passwordHash;
    private String kakaoId;
    private MemberProfile profile;
    private MemberConsent consent;
    private final LocalDateTime joinedAt;
    private int failedLoginCount;
    private LocalDateTime lockedUntil;
    /** 이 시각(초 단위) 이전에 발급된 토큰은 무효(비밀번호 변경·재설정 때 다른 기기 로그인을 끊는다) */
    private LocalDateTime tokensRevokedAt;

    public MemberAccount(String loginId, String passwordHash, MemberProfile profile, MemberConsent consent,
                         LocalDateTime joinedAt, int failedLoginCount, LocalDateTime lockedUntil) {
        this(loginId, passwordHash, null, profile, consent, joinedAt, failedLoginCount, lockedUntil);
    }

    @SuppressWarnings("java:S107")
    public MemberAccount(String loginId, String passwordHash, String kakaoId, MemberProfile profile,
                         MemberConsent consent, LocalDateTime joinedAt, int failedLoginCount, LocalDateTime lockedUntil) {
        this.kakaoId = kakaoId;
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.profile = profile == null ? MemberProfile.EMPTY : profile;
        this.consent = consent;
        this.joinedAt = joinedAt;
        this.failedLoginCount = failedLoginCount;
        this.lockedUntil = lockedUntil;
    }

    public static MemberAccount join(String loginId, String passwordHash, MemberProfile profile, MemberConsent consent,
                                     LocalDateTime now) {
        // 선택 정보 동의가 없으면 선택 정보를 저장하지 않는다
        MemberProfile kept = consent.optionalAgreedAt() == null ? MemberProfile.EMPTY : profile;
        return new MemberAccount(loginId, passwordHash, kept, consent, now, 0, null);
    }

    /** 카카오 간편로그인으로 가입하는 회원(아이디·비밀번호 없음) */
    public static MemberAccount kakao(String kakaoId, MemberProfile profile, MemberConsent consent, LocalDateTime now) {
        MemberProfile kept = consent.optionalAgreedAt() == null ? MemberProfile.EMPTY : profile;
        return new MemberAccount(null, null, kakaoId, kept, consent, now, 0, null);
    }

    /** 일반 가입 회원에 카카오를 연결. 다른 카카오 계정이 이미 연결돼 있으면 false. */
    public boolean linkKakao(String kakaoId) {
        if (this.kakaoId != null) {
            return this.kakaoId.equals(kakaoId);
        }
        this.kakaoId = kakaoId;
        return true;
    }

    /** 아이디·비밀번호로 로그인할 수 있는 계정인지(카카오로만 가입했으면 false) */
    public boolean hasPassword() {
        return loginId != null && passwordHash != null;
    }

    /** 휴대폰 인증으로 비밀번호를 새로 정한다. 잠금·실패 횟수도 푼다. 아이디가 없는(카카오 전용) 계정은 쓸 수 없다. */
    public void resetPassword(String passwordHash) {
        if (loginId == null) {
            throw new IllegalStateException("login id required");
        }
        this.passwordHash = passwordHash;
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    /** 선택 정보 동의(값 저장) 또는 철회(profile null: 값 삭제) */
    public void updateOptional(MemberProfile newProfile, LocalDateTime now) {
        boolean agreed = newProfile != null;
        this.profile = agreed ? newProfile : MemberProfile.EMPTY;
        LocalDateTime agreedAt = agreed ? (consent.optionalAgreedAt() != null ? consent.optionalAgreedAt() : now) : null;
        this.consent = new MemberConsent(consent.termsVersion(), consent.privacyVersion(), consent.agreedAt(), agreedAt,
            consent.marketingAgreed(), consent.marketingAgreedAt());
    }

    /** 광고 수신 동의·철회. 바뀌었을 때만 처리 시각을 남긴다(철회하면 시각 없음). 바뀌면 true. */
    public boolean updateMarketing(boolean agreed, LocalDateTime now) {
        if (consent.marketingAgreed() == agreed) {
            return false;
        }
        this.consent = new MemberConsent(consent.termsVersion(), consent.privacyVersion(), consent.agreedAt(),
            consent.optionalAgreedAt(), agreed, agreed ? now : null);
        return true;
    }

    /** 저장된 값 복원용 */
    public MemberAccount withTokensRevokedAt(LocalDateTime tokensRevokedAt) {
        this.tokensRevokedAt = tokensRevokedAt;
        return this;
    }

    /** 지금까지 발급된 토큰을 모두 무효로 한다(이후 새로 발급한 토큰만 통과) */
    public void revokeTokens(LocalDateTime now) {
        this.tokensRevokedAt = now;
    }

    /**
     * 받을 수 있는 토큰인지: 이 계정으로 가입한 뒤(탈퇴 전 토큰이 재가입 후 되살아나지 않게),
     * 마지막 토큰 무효화 뒤에 발급된 토큰. JWT iat 는 초 단위라 기준 시각도 초로 내려 비교한다.
     */
    public boolean acceptsTokenIssuedAt(LocalDateTime issuedAt) {
        if (issuedAt == null) {
            return true;
        }
        return notBefore(issuedAt, joinedAt) && notBefore(issuedAt, tokensRevokedAt);
    }

    private static boolean notBefore(LocalDateTime issuedAt, LocalDateTime from) {
        return from == null || !issuedAt.isBefore(from.truncatedTo(ChronoUnit.SECONDS));
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** 비밀번호가 틀렸을 때. 5회 연속이면 10분 잠그고 횟수를 비운다. */
    public void recordLoginFailure(LocalDateTime now) {
        failedLoginCount++;
        if (failedLoginCount >= MAX_LOGIN_FAILURES) {
            lockedUntil = now.plus(LOCK_DURATION);
            failedLoginCount = 0;
        }
    }

    /** 로그인 성공. 바뀐 게 있으면 true(저장 필요). */
    public boolean recordLoginSuccess() {
        boolean changed = failedLoginCount != 0 || lockedUntil != null;
        failedLoginCount = 0;
        lockedUntil = null;
        return changed;
    }

    public String getLoginId() { return loginId; }
    public String getPasswordHash() { return passwordHash; }
    public String getKakaoId() { return kakaoId; }
    public MemberProfile getProfile() { return profile; }
    public MemberConsent getConsent() { return consent; }
    public LocalDateTime getJoinedAt() { return joinedAt; }
    public int getFailedLoginCount() { return failedLoginCount; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public LocalDateTime getTokensRevokedAt() { return tokensRevokedAt; }
}

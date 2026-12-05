package com.greenlink.shopcore.domain.customer.model;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 회원 계정(일반 가입). 아이디·비밀번호 해시, 선택 정보, 동의 기록, 로그인 실패 상태.
 * 선택 정보는 선택 정보 수집에 동의했을 때만 있다.
 */
public class MemberAccount {

    public static final int MAX_LOGIN_FAILURES = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(10);

    private final String loginId;
    private final String passwordHash;
    private final MemberProfile profile;
    private final MemberConsent consent;
    private final LocalDateTime joinedAt;
    private int failedLoginCount;
    private LocalDateTime lockedUntil;

    public MemberAccount(String loginId, String passwordHash, MemberProfile profile, MemberConsent consent,
                         LocalDateTime joinedAt, int failedLoginCount, LocalDateTime lockedUntil) {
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
    public MemberProfile getProfile() { return profile; }
    public MemberConsent getConsent() { return consent; }
    public LocalDateTime getJoinedAt() { return joinedAt; }
    public int getFailedLoginCount() { return failedLoginCount; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
}

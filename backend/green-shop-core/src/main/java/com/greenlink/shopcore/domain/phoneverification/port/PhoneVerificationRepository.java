package com.greenlink.shopcore.domain.phoneverification.port;

import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PhoneVerificationRepository {
    /** 새로 발급한 건 저장 */
    PhoneVerification save(PhoneVerification verification);
    /** 시도 1회 차지: attempts < max 이고 미인증일 때만 +1. 차지했으면 true. */
    boolean claimAttempt(Long id, int max);
    /** 미인증일 때만 인증 완료·토큰 기록. 기록했으면 true. */
    boolean markVerified(Long id, String tokenHash, LocalDateTime tokenExpiresAt, LocalDateTime verifiedAt);
    /** 아직 소진 전일 때만 소진. 소진했으면 true. */
    boolean markConsumed(Long id, LocalDateTime consumedAt);
    void delete(Long id);
    /** 이 브랜드·번호로 가장 최근에 발급한 건 */
    Optional<PhoneVerification> findLatest(Long brandId, String phone);
    long countIssuedSince(Long brandId, String phone, LocalDateTime since);
    Optional<PhoneVerification> findByTokenHash(String tokenHash);
}

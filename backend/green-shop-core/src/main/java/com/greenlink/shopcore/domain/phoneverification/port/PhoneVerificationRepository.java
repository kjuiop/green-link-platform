package com.greenlink.shopcore.domain.phoneverification.port;

import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PhoneVerificationRepository {
    PhoneVerification save(PhoneVerification verification);
    void delete(Long id);
    /** 이 브랜드·번호로 가장 최근에 발급한 건 */
    Optional<PhoneVerification> findLatest(Long brandId, String phone);
    long countIssuedSince(Long brandId, String phone, LocalDateTime since);
    Optional<PhoneVerification> findByTokenHash(String tokenHash);
}

package com.greenlink.shop.adapter.out.persistence.phoneverification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

interface PhoneVerificationJpaRepository extends JpaRepository<PhoneVerificationJpaEntity, Long> {
    Optional<PhoneVerificationJpaEntity> findFirstByBrandIdAndPhoneOrderByCreatedAtDescIdDesc(Long brandId, String phone);
    long countByBrandIdAndPhoneAndCreatedAtAfter(Long brandId, String phone, LocalDateTime since);
    Optional<PhoneVerificationJpaEntity> findByTokenHash(String tokenHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PhoneVerificationJpaEntity v set v.attempts = v.attempts + 1"
        + " where v.id = :id and v.attempts < :max and v.verifiedAt is null")
    int claimAttempt(@Param("id") Long id, @Param("max") int max);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PhoneVerificationJpaEntity v set v.verifiedAt = :verifiedAt, v.tokenHash = :tokenHash,"
        + " v.tokenExpiresAt = :tokenExpiresAt where v.id = :id and v.verifiedAt is null")
    int markVerified(@Param("id") Long id, @Param("tokenHash") String tokenHash,
                     @Param("tokenExpiresAt") LocalDateTime tokenExpiresAt, @Param("verifiedAt") LocalDateTime verifiedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PhoneVerificationJpaEntity v set v.consumedAt = :consumedAt"
        + " where v.id = :id and v.consumedAt is null")
    int markConsumed(@Param("id") Long id, @Param("consumedAt") LocalDateTime consumedAt);
}

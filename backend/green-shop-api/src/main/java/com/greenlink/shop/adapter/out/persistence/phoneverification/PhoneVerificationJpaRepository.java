package com.greenlink.shop.adapter.out.persistence.phoneverification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

interface PhoneVerificationJpaRepository extends JpaRepository<PhoneVerificationJpaEntity, Long> {
    Optional<PhoneVerificationJpaEntity> findFirstByBrandIdAndPhoneOrderByCreatedAtDescIdDesc(Long brandId, String phone);
    long countByBrandIdAndPhoneAndCreatedAtAfter(Long brandId, String phone, LocalDateTime since);
    Optional<PhoneVerificationJpaEntity> findByTokenHash(String tokenHash);
}

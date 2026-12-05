package com.greenlink.shop.adapter.out.persistence.phoneverification;

import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification;
import com.greenlink.shopcore.domain.phoneverification.port.PhoneVerificationRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
@Transactional
class PhoneVerificationPersistenceAdapter implements PhoneVerificationRepository {

    private final PhoneVerificationJpaRepository jpaRepository;

    PhoneVerificationPersistenceAdapter(PhoneVerificationJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public PhoneVerification save(PhoneVerification verification) {
        return jpaRepository.save(PhoneVerificationJpaEntity.from(verification)).toDomain();
    }

    @Override
    public boolean claimAttempt(Long id, int max) {
        return jpaRepository.claimAttempt(id, max) == 1;
    }

    @Override
    public boolean markVerified(Long id, String tokenHash, LocalDateTime tokenExpiresAt, LocalDateTime verifiedAt) {
        return jpaRepository.markVerified(id, tokenHash, tokenExpiresAt, verifiedAt) == 1;
    }

    @Override
    public boolean markConsumed(Long id, LocalDateTime consumedAt) {
        return jpaRepository.markConsumed(id, consumedAt) == 1;
    }

    @Override
    public void delete(Long id) {
        jpaRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PhoneVerification> findLatest(Long brandId, String phone) {
        return jpaRepository.findFirstByBrandIdAndPhoneOrderByCreatedAtDescIdDesc(brandId, phone)
            .map(PhoneVerificationJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public long countIssuedSince(Long brandId, String phone, LocalDateTime since) {
        return jpaRepository.countByBrandIdAndPhoneAndCreatedAtAfter(brandId, phone, since);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PhoneVerification> findByTokenHash(String tokenHash) {
        return jpaRepository.findByTokenHash(tokenHash).map(PhoneVerificationJpaEntity::toDomain);
    }
}

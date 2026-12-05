package com.greenlink.shop.adapter.out.persistence.phoneverification;

import com.greenlink.shopcore.domain.phoneverification.model.PhoneVerification;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_phone_verifications", indexes = {
    @Index(name = "idx_shop_phone_verifications_brand_phone_created", columnList = "brand_id, phone, created_at"),
    @Index(name = "idx_shop_phone_verifications_token", columnList = "token_hash")})
public class PhoneVerificationJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    /** 숫자만 */
    @Column(nullable = false, length = 20)
    private String phone;

    @Column(name = "code_salt", nullable = false, length = 32)
    private String codeSalt;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected PhoneVerificationJpaEntity() {}

    static PhoneVerificationJpaEntity from(PhoneVerification v) {
        PhoneVerificationJpaEntity e = new PhoneVerificationJpaEntity();
        e.id = v.getId();
        e.brandId = v.getBrandId();
        e.phone = v.getPhone();
        e.codeSalt = v.getCodeSalt();
        e.codeHash = v.getCodeHash();
        e.expiresAt = v.getExpiresAt();
        e.attempts = v.getAttempts();
        e.verifiedAt = v.getVerifiedAt();
        e.tokenHash = v.getTokenHash();
        e.tokenExpiresAt = v.getTokenExpiresAt();
        e.consumedAt = v.getConsumedAt();
        e.createdAt = v.getCreatedAt();
        return e;
    }

    PhoneVerification toDomain() {
        return PhoneVerification.restore(id, brandId, phone, codeSalt, codeHash, expiresAt, attempts, verifiedAt,
            tokenHash, tokenExpiresAt, consumedAt, createdAt);
    }
}

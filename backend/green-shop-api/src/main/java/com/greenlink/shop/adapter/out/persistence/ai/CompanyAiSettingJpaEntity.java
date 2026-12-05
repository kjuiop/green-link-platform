package com.greenlink.shop.adapter.out.persistence.ai;

import com.greenlink.shopcore.domain.ai.model.AiProvider;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_company_ai_settings",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_company_ai_settings_company", columnNames = "company_id"))
public class CompanyAiSettingJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiProvider provider;

    @Column(name = "api_key_cipher", nullable = false, columnDefinition = "TEXT")
    private String apiKeyCipher;

    @Column(name = "key_last4", nullable = false, length = 4)
    private String keyLast4;

    @Column(length = 100)
    private String model;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "updated_by_admin_id")
    private Long updatedByAdminId;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected CompanyAiSettingJpaEntity() {}

    static CompanyAiSettingJpaEntity from(CompanyAiSetting s) {
        CompanyAiSettingJpaEntity e = new CompanyAiSettingJpaEntity();
        e.companyId = s.getCompanyId();
        e.apply(s);
        return e;
    }

    void apply(CompanyAiSetting s) {
        this.provider = s.getProvider();
        this.apiKeyCipher = s.getEncryptedKey();
        this.keyLast4 = s.getKeyLast4();
        this.model = s.getModel();
        this.enabled = s.isEnabled();
        this.updatedByAdminId = s.getUpdatedByAdminId();
        this.updatedAt = s.getUpdatedAt();
    }

    CompanyAiSetting toDomain() {
        return CompanyAiSetting.of(id, version, companyId, provider, apiKeyCipher, keyLast4, model, enabled,
            updatedByAdminId, updatedAt);
    }
}

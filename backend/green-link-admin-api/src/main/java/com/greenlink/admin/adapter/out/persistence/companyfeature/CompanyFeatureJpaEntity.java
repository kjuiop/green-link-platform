package com.greenlink.admin.adapter.out.persistence.companyfeature;

import com.greenlink.admin.adapter.out.persistence.BaseJpaEntity;
import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.domain.companyfeature.model.CompanyFeatureSetting;
import jakarta.persistence.*;

@Entity
@Table(name = "company_features",
        uniqueConstraints = @UniqueConstraint(name = "uk_company_features_company_feature",
                columnNames = {"company_id", "feature_code"}))
public class CompanyFeatureJpaEntity extends BaseJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "feature_code", nullable = false, length = 50)
    private CompanyFeature feature;

    @Column(nullable = false)
    private boolean enabled;

    protected CompanyFeatureJpaEntity() {}

    static CompanyFeatureJpaEntity of(Long companyId, CompanyFeature feature, boolean enabled) {
        CompanyFeatureJpaEntity e = new CompanyFeatureJpaEntity();
        e.companyId = companyId;
        e.feature = feature;
        e.enabled = enabled;
        return e;
    }

    boolean isEnabled() {
        return enabled;
    }

    void changeEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    CompanyFeatureSetting toDomain() {
        return new CompanyFeatureSetting(companyId, feature, enabled);
    }
}

package com.greenlink.admin.adapter.out.persistence.companyfeature;

import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.domain.companyfeature.model.CompanyFeatureSetting;
import com.greenlink.core.domain.companyfeature.port.CompanyFeatureRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CompanyFeatureRepositoryAdapter implements CompanyFeatureRepository {

    private final CompanyFeatureJpaRepository jpaRepository;

    public CompanyFeatureRepositoryAdapter(CompanyFeatureJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public boolean isEnabled(Long companyId, CompanyFeature feature) {
        return jpaRepository.findByCompanyIdAndFeature(companyId, feature)
                .map(CompanyFeatureJpaEntity::isEnabled)
                .orElse(false);
    }

    @Override
    public List<CompanyFeatureSetting> findAllByCompanyId(Long companyId) {
        return jpaRepository.findAllByCompanyId(companyId).stream()
                .map(CompanyFeatureJpaEntity::toDomain)
                .toList();
    }

    @Override
    public CompanyFeatureSetting upsert(Long companyId, CompanyFeature feature, boolean enabled) {
        CompanyFeatureJpaEntity entity = jpaRepository.findByCompanyIdAndFeature(companyId, feature).orElse(null);
        if (entity != null) {
            entity.changeEnabled(enabled);
            return jpaRepository.save(entity).toDomain();
        }
        try {
            return jpaRepository.saveAndFlush(CompanyFeatureJpaEntity.of(companyId, feature, enabled)).toDomain();
        } catch (DataIntegrityViolationException e) {
            CompanyFeatureJpaEntity existing = jpaRepository.findByCompanyIdAndFeature(companyId, feature)
                    .orElseThrow(() -> e);
            existing.changeEnabled(enabled);
            return jpaRepository.save(existing).toDomain();
        }
    }
}

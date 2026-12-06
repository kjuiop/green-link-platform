package com.greenlink.shop.adapter.out.persistence.ai;

import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import com.greenlink.shopcore.domain.ai.port.CompanyAiSettingRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
class CompanyAiSettingPersistenceAdapter implements CompanyAiSettingRepository {

    private final CompanyAiSettingJpaRepository jpaRepository;

    CompanyAiSettingPersistenceAdapter(CompanyAiSettingJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompanyAiSetting> findByCompanyId(Long companyId) {
        return jpaRepository.findByCompanyId(companyId).map(CompanyAiSettingJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public CompanyAiSetting save(CompanyAiSetting setting) {
        CompanyAiSettingJpaEntity entity;
        if (setting.getId() == null) {
            entity = CompanyAiSettingJpaEntity.from(setting);
        } else {
            entity = jpaRepository.findById(setting.getId()).orElseThrow();
            entity.apply(setting);
        }
        return jpaRepository.save(entity).toDomain();
    }

    @Override
    @Transactional
    public void deleteByCompanyId(Long companyId) {
        jpaRepository.deleteByCompanyId(companyId);
    }
}

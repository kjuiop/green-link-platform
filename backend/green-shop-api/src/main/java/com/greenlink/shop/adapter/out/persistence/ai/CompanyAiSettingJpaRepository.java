package com.greenlink.shop.adapter.out.persistence.ai;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

interface CompanyAiSettingJpaRepository extends JpaRepository<CompanyAiSettingJpaEntity, Long> {
    Optional<CompanyAiSettingJpaEntity> findByCompanyId(Long companyId);
    void deleteByCompanyId(Long companyId);
}

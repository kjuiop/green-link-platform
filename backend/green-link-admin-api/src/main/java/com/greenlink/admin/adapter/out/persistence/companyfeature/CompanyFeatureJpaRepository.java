package com.greenlink.admin.adapter.out.persistence.companyfeature;

import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyFeatureJpaRepository extends JpaRepository<CompanyFeatureJpaEntity, Long> {

    Optional<CompanyFeatureJpaEntity> findByCompanyIdAndFeature(Long companyId, CompanyFeature feature);

    List<CompanyFeatureJpaEntity> findAllByCompanyId(Long companyId);
}

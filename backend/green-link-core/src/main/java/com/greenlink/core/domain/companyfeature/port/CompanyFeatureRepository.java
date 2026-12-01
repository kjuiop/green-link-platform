package com.greenlink.core.domain.companyfeature.port;

import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.domain.companyfeature.model.CompanyFeatureSetting;

import java.util.List;

public interface CompanyFeatureRepository {

    boolean isEnabled(Long companyId, CompanyFeature feature);

    List<CompanyFeatureSetting> findAllByCompanyId(Long companyId);

    CompanyFeatureSetting upsert(Long companyId, CompanyFeature feature, boolean enabled);
}

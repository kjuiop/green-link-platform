package com.greenlink.core.application.companyfeature.usecase;

import com.greenlink.core.domain.companyfeature.model.CompanyFeature;

public interface CheckCompanyFeatureUseCase {
    boolean isEnabled(Long companyId, CompanyFeature feature);
}

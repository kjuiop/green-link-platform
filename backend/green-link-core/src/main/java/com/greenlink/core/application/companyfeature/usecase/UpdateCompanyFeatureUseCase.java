package com.greenlink.core.application.companyfeature.usecase;

import com.greenlink.core.application.companyfeature.dto.CompanyFeatureResult;

public interface UpdateCompanyFeatureUseCase {
    CompanyFeatureResult update(Long companyId, String code, boolean enabled);
}

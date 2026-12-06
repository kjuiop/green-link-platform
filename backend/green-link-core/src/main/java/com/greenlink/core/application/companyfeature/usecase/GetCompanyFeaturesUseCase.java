package com.greenlink.core.application.companyfeature.usecase;

import com.greenlink.core.application.companyfeature.dto.CompanyFeatureResult;

import java.util.List;

public interface GetCompanyFeaturesUseCase {
    List<CompanyFeatureResult> getFeatures(Long companyId);
}

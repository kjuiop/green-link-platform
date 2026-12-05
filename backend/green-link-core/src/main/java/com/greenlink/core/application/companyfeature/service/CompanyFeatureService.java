package com.greenlink.core.application.companyfeature.service;

import com.greenlink.core.application.companyfeature.dto.CompanyFeatureResult;
import com.greenlink.core.application.companyfeature.usecase.CheckCompanyFeatureUseCase;
import com.greenlink.core.application.companyfeature.usecase.GetCompanyFeaturesUseCase;
import com.greenlink.core.application.companyfeature.usecase.UpdateCompanyFeatureUseCase;
import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.company.port.CompanyRepository;
import com.greenlink.core.domain.companyfeature.model.CompanyFeature;
import com.greenlink.core.domain.companyfeature.model.CompanyFeatureSetting;
import com.greenlink.core.domain.companyfeature.port.CompanyFeatureRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.companyfeature.CompanyFeatureErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CompanyFeatureService
        implements GetCompanyFeaturesUseCase, UpdateCompanyFeatureUseCase, CheckCompanyFeatureUseCase {

    private final CompanyFeatureRepository featureRepository;
    private final CompanyRepository companyRepository;

    public CompanyFeatureService(CompanyFeatureRepository featureRepository, CompanyRepository companyRepository) {
        this.featureRepository = featureRepository;
        this.companyRepository = companyRepository;
    }

    @Override
    public boolean isEnabled(Long companyId, CompanyFeature feature) {
        return companyId != null && featureRepository.isEnabled(companyId, feature);
    }

    @Override
    public List<CompanyFeatureResult> getFeatures(Long companyId) {
        Company company = findCompany(companyId);
        Map<CompanyFeature, Boolean> enabled = featureRepository.findAllByCompanyId(companyId).stream()
                .collect(Collectors.toMap(CompanyFeatureSetting::feature, CompanyFeatureSetting::enabled));
        return Arrays.stream(CompanyFeature.values())
                .map(f -> toResult(f, enabled.getOrDefault(f, false), company))
                .toList();
    }

    @Override
    @Transactional
    public CompanyFeatureResult update(Long companyId, String code, boolean enabled) {
        Company company = findCompany(companyId);
        CompanyFeature feature = parse(code);
        if (enabled && !feature.isAllowedFor(company.getType())) {
            throw new BusinessException(CompanyFeatureErrorCode.FEATURE_TYPE_NOT_ALLOWED);
        }
        CompanyFeatureSetting saved = featureRepository.upsert(companyId, feature, enabled);
        return toResult(feature, saved.enabled(), company);
    }

    private Company findCompany(Long companyId) {
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new BusinessException(CompanyFeatureErrorCode.COMPANY_NOT_FOUND));
    }

    private CompanyFeature parse(String code) {
        return Arrays.stream(CompanyFeature.values())
                .filter(f -> f.name().equals(code))
                .findFirst()
                .orElseThrow(() -> new BusinessException(CompanyFeatureErrorCode.FEATURE_NOT_FOUND));
    }

    private CompanyFeatureResult toResult(CompanyFeature feature, boolean enabled, Company company) {
        return new CompanyFeatureResult(feature.name(), feature.getLabel(), enabled,
                feature.isAllowedFor(company.getType()));
    }
}

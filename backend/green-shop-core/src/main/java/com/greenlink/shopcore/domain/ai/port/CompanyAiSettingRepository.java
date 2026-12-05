package com.greenlink.shopcore.domain.ai.port;

import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;

import java.util.Optional;

public interface CompanyAiSettingRepository {
    Optional<CompanyAiSetting> findByCompanyId(Long companyId);
    CompanyAiSetting save(CompanyAiSetting setting);
    void deleteByCompanyId(Long companyId);
}

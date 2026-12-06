package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.port.SecretCipher;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;
import com.greenlink.shopcore.domain.ai.port.CompanyAiSettingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** 회사 AI 설정 조회와 키 복호화. 키는 AI 를 실제로 부를 때만 credentials 로 복호화한다. */
@Component
public class AiCredentialProvider {

    private final CompanyAiSettingRepository settingRepository;
    private final SecretCipher cipher;
    private final String defaultModel;

    public AiCredentialProvider(CompanyAiSettingRepository settingRepository, SecretCipher cipher,
                                @Value("${shop.ai.default-model:claude-haiku-5-5}") String defaultModel) {
        this.settingRepository = settingRepository;
        this.cipher = cipher;
        this.defaultModel = defaultModel;
    }

    public Optional<CompanyAiSetting> enabledSetting(Long companyId) {
        return settingRepository.findByCompanyId(companyId).filter(CompanyAiSetting::isEnabled);
    }

    public AiCredentials credentials(CompanyAiSetting setting) {
        return new AiCredentials(setting.getCompanyId(), setting.getProvider(), cipher.decrypt(setting.getEncryptedKey()),
            setting.getModel() != null ? setting.getModel() : defaultModel);
    }
}

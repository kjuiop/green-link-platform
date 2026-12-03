package com.greenlink.shopcore.application.ai.dto;

import com.greenlink.shopcore.domain.ai.model.AiProvider;
import com.greenlink.shopcore.domain.ai.model.CompanyAiSetting;

import java.time.LocalDateTime;

/** 키·암호문은 어떤 필드로도 담지 않는다. verification 은 키를 확인한 응답에서만 채워진다. */
public record AiSettingSummary(boolean configured, AiProvider provider, String keyLast4, String model,
                               boolean enabled, LocalDateTime updatedAt, AiVerification verification) {

    public static AiSettingSummary notConfigured() {
        return new AiSettingSummary(false, null, null, null, false, null, null);
    }

    public static AiSettingSummary from(CompanyAiSetting s) {
        return new AiSettingSummary(true, s.getProvider(), s.getKeyLast4(), s.getModel(), s.isEnabled(), s.getUpdatedAt(), null);
    }

    public AiSettingSummary withVerification(AiVerification verification) {
        return new AiSettingSummary(configured, provider, keyLast4, model, enabled, updatedAt, verification);
    }
}

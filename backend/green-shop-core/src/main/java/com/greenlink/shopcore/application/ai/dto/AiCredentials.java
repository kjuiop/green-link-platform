package com.greenlink.shopcore.application.ai.dto;

import com.greenlink.shopcore.domain.ai.model.AiProvider;

/** companyId 는 호출 비용·사용량 추적(로그)용이다. */
public record AiCredentials(Long companyId, AiProvider provider, String apiKey, String model) {

    @Override
    public String toString() {
        return "AiCredentials[companyId=" + companyId + ", provider=" + provider + ", model=" + model + ", apiKey=****]";
    }
}

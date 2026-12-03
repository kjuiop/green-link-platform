package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.ai.dto.AiSettingSummary;

import java.time.LocalDateTime;

public record AiSettingResponse(boolean configured, String provider, String keyLast4, String model, boolean enabled,
                                LocalDateTime updatedAt) {

    public static AiSettingResponse from(AiSettingSummary s) {
        return new AiSettingResponse(s.configured(), s.provider() == null ? null : s.provider().name(), s.keyLast4(),
            s.model(), s.enabled(), s.updatedAt());
    }
}

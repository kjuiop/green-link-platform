package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.ai.dto.AiSettingSummary;
import com.greenlink.shopcore.application.ai.dto.AiVerification;

import java.time.LocalDateTime;

public record AiSettingResponse(boolean configured, String provider, String keyLast4, String model, boolean enabled,
                                LocalDateTime updatedAt, Verification verification) {

    public record Verification(boolean ok, String code, String message) {
        static Verification from(AiVerification v) {
            return v == null ? null : new Verification(v.ok(), v.code(), v.message());
        }
    }

    public static AiSettingResponse from(AiSettingSummary s) {
        return new AiSettingResponse(s.configured(), s.provider() == null ? null : s.provider().name(), s.keyLast4(),
            s.model(), s.enabled(), s.updatedAt(), Verification.from(s.verification()));
    }
}

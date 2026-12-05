package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.Size;

/** apiKey 를 비우면 기존 키를 유지하고 모델·사용 여부만 바꾼다. */
public record AiSettingRequest(@Size(max = 300) String apiKey, @Size(max = 100) String model, boolean enabled) {

    @Override
    public String toString() {
        return "AiSettingRequest[apiKey=****, model=" + model + ", enabled=" + enabled + "]";
    }
}

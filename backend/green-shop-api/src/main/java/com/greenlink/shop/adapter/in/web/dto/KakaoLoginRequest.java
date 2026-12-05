package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KakaoLoginRequest(@NotBlank @Size(max = 500) String code, @NotBlank @Size(max = 300) String redirectUri) {
}

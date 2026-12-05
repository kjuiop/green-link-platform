package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerLoginRequest(@NotBlank @Size(max = 20) String loginId, @NotBlank @Size(max = 64) String password) {
}

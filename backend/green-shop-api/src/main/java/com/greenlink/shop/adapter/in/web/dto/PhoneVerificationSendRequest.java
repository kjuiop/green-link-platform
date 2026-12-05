package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PhoneVerificationSendRequest(@NotBlank @Size(max = 20) String phone) {
}

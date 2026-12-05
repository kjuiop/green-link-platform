package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PhoneVerificationConfirmRequest(@NotBlank @Size(max = 20) String phone,
                                              @NotBlank @Size(max = 10) String code) {
}

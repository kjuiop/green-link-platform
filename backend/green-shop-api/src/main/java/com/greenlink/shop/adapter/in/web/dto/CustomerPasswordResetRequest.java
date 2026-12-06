package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerPasswordResetRequest(@NotBlank @Size(max = 20) String phone,
                                           @NotBlank @Size(max = 200) String verificationToken,
                                           @NotBlank @Size(max = 64) String newPassword) {
}

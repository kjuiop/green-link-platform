package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerPasswordChangeRequest(@NotBlank @Size(max = 64) String currentPassword,
                                            @NotBlank @Size(max = 64) String newPassword) {
}

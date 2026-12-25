package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OnurimReviewRejectRequest(@NotBlank @Size(max = 500) String reason) {}

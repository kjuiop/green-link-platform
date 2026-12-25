package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.onurim.dto.OnurimCompanyType;
import jakarta.validation.constraints.NotNull;

public record OnurimReviewApproveRequest(@NotNull OnurimCompanyType type) {}

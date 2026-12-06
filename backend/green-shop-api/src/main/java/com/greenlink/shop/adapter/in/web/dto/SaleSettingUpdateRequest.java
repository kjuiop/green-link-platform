package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;

public record SaleSettingUpdateRequest(@Positive @Max(1_000_000_000L) Long salePrice, boolean displayYn) {}

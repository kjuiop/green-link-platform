package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** expectedTotalAmount: 후보 목록에서 본 온우림 결제 금액 */
public record ReassignOrderRequest(@NotNull Long vendorCompanyId, @NotNull @PositiveOrZero Long expectedTotalAmount) {}

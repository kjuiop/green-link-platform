package com.greenlink.admin.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 거절된 shop 주문 다시 발주(#1072). expectedTotalAmount: shop 이 후보 목록에서 본 금액(다르면 PRICE_CHANGED). */
public record ShopReassignOrderRequest(@NotNull Long vendorCompanyId, @NotNull @PositiveOrZero Long expectedTotalAmount,
                                       String sido, String sigungu) {}

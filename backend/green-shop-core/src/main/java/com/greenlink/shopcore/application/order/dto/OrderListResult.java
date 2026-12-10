package com.greenlink.shopcore.application.order.dto;

import com.greenlink.shopcore.domain.order.model.ShopOrderPage;

/** 목록 + 같은 조건 판매금액 합 + 브랜드 전체 미확인 건수(#1085) */
public record OrderListResult(ShopOrderPage page, long totalAmount, long uncheckedCount) {}

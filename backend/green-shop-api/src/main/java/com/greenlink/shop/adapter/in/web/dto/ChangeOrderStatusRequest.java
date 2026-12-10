package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import jakarta.validation.constraints.NotNull;

/** 고객 주문 상태 변경(#1091). reason 은 취소일 때 필수 */
public record ChangeOrderStatusRequest(@NotNull ShopOrderStatusChange change, String reason) {}

package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 발주된 주문 배송지 수정(#1196): 배송지 한 칸 + 빈소·호실 + 화면이 연 주문 버전 */
public record ChangeDeliveryRequest(
    @NotBlank @Size(max = 200) String deliveryPlace,
    @Size(max = 200) String addressDetail,
    @NotNull Long version
) {}

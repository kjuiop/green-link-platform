package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** 토스 결제 성공 화면이 받은 값(paymentKey·amount). 주문번호는 경로 */
public record PaymentConfirmRequest(@NotBlank @Size(max = 200) String paymentKey, @PositiveOrZero long amount) {
}

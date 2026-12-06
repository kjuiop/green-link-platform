package com.greenlink.shopcore.application.payment.dto;

/** 결제창을 띄우는 데 필요한 공개 값(토스 클라이언트 키) */
public record PaymentConfig(String clientKey) {
}

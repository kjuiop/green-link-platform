package com.greenlink.shopcore.application.payment.dto;

import java.time.LocalDateTime;

/** 결제사 승인 결과 */
public record PaymentApproval(String paymentKey, String orderId, String method, long totalAmount,
                              LocalDateTime approvedAt) {
}

package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/**
 * 결제 승인 정보(토스 승인 응답). 결제 완료 주문에만 있고, 관리자 테스트 결제는 null.
 * method: 토스 결제수단(카드·간편결제·계좌이체 등), amount: 승인 금액(= 주문 총액)
 */
public record ShopOrderPayment(String provider, String paymentKey, String method, long amount,
                               LocalDateTime approvedAt) {

    public static final String TOSS = "TOSS";
}

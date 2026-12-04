package com.greenlink.shopcore.domain.order.model;

/**
 * PAYMENT_PENDING ─(기한)→ EXPIRED
 *       └ 결제 완료 → PAID ─온우림 발주 성공→ ORDERED
 *                        └ 거절·재시도 소진 → ORDER_FAILED ─(운영자 다시 시도)→ PAID
 */
public enum ShopOrderStatus {
    PAYMENT_PENDING,
    EXPIRED,
    PAID,
    ORDERED,
    ORDER_FAILED
}

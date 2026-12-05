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
    ORDER_FAILED;

    /** 결제가 끝난 상태(매출·고객 결제 합계에 넣는다) */
    public static final java.util.List<ShopOrderStatus> PAID_STATUSES = java.util.List.of(PAID, ORDERED, ORDER_FAILED);
}

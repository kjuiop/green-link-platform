package com.greenlink.shopcore.domain.order.model;

/**
 * 고객 주문 상태(직원 축). 발주 상태({@link ShopOrderStatus})·온우림 진행({@link OnurimProgress})과 따로 간다.
 * <pre>
 * RECEIVED(접수) ─→ ON_HOLD(보류) ─→ RECEIVED
 *     │                 └──→ CANCELLED
 *     ├─→ COMPLETED(완료) — 직원 또는 온우림 배송완료
 *     └─→ CANCELLED(취소) — 결제 기한 만료 포함
 * </pre>
 */
public enum ShopCustomerOrderStatus {
    RECEIVED,
    ON_HOLD,
    COMPLETED,
    CANCELLED
}

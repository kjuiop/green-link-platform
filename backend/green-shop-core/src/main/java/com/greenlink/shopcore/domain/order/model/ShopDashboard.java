package com.greenlink.shopcore.domain.order.model;

import java.util.List;

/**
 * 운영자 대시보드 요약(한 브랜드).
 * 확인 필요 = 발주 실패 + 거절·취소 + 지연 (서로 겹치지 않음, {@link ShopOrderProgressFilter#ATTENTION} 과 같은 범위).
 */
public record ShopDashboard(
    long todayOrders,
    long todayPaidAmount,
    long orderFailed,
    long rejectedOrCancelled,
    long delayed,
    long paymentPending,
    long waiting,
    long preparing,
    long exposedProducts,
    long reverseMarginProducts,
    List<ShopOrder> recentOrders,
    /** 처리할 주문 요약(#1089) — 주문 관리 카드와 같은 숫자 */
    OrderSummary work
) {
    public long attention() {
        return orderFailed + rejectedOrCancelled + delayed;
    }
}

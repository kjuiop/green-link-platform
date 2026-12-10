package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/**
 * 운영자 주문 목록의 진행 필터. 영속 어댑터의 조회 조건과 같은 규칙이며 {@link #matches} 가 기준이다.
 * <ul>
 *   <li>DELAYED: 발주 완료 + 온우림 진행이 끝나지 않음(미확인·PENDING·ACCEPTED) + 배송 일시가 지남 ({@link ShopOrder#isDelayed})</li>
 *   <li>REJECTED_OR_CANCELLED: 발주 완료 + 온우림 REJECTED·CANCELLED</li>
 *   <li>ATTENTION(확인 필요): 발주 실패 또는 위 두 조건. 직원이 고객 주문을 취소한 주문은 뺀다(온우림 취소 후 shop 취소, #1109)</li>
 *   <li>WAITING(수락 대기): 발주 완료 + 온우림 미확인·PENDING</li>
 *   <li>PREPARING(준비 중): 발주 완료 + 온우림 ACCEPTED</li>
 * </ul>
 */
public enum ShopOrderProgressFilter {
    ATTENTION, DELAYED, REJECTED_OR_CANCELLED, WAITING, PREPARING;

    public boolean matches(ShopOrder order, LocalDateTime now) {
        return switch (this) {
            case DELAYED -> order.isDelayed(now);
            case REJECTED_OR_CANCELLED -> isRejectedOrCancelled(order);
            case ATTENTION -> order.getOrderStatus() != ShopCustomerOrderStatus.CANCELLED
                && (order.getStatus() == ShopOrderStatus.ORDER_FAILED || isRejectedOrCancelled(order) || order.isDelayed(now));
            case WAITING -> order.getStatus() == ShopOrderStatus.ORDERED
                && (order.getProgress().status() == null || OnurimProgress.PENDING.equals(order.getProgress().status()));
            case PREPARING -> order.getStatus() == ShopOrderStatus.ORDERED
                && OnurimProgress.ACCEPTED.equals(order.getProgress().status());
        };
    }

    private static boolean isRejectedOrCancelled(ShopOrder order) {
        String s = order.getProgress().status();
        return order.getStatus() == ShopOrderStatus.ORDERED
            && (OnurimProgress.REJECTED.equals(s) || OnurimProgress.CANCELLED.equals(s));
    }
}

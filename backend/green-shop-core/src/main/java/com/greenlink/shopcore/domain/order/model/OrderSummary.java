package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 처리할 주문 요약(#1089). 숫자마다 주문 관리 목록의 같은 조건으로 센다 — 카드를 누르면 같은 건수가 보인다.
 * todayDelivery: 접수 상태 + 오늘 배송 / unchecked: 미확인 / notDispatched: 접수 상태 + 미발주 /
 * attention: 온우림 확인 필요(발주 실패·거절·취소·지연)
 */
public record OrderSummary(long todayDelivery, long unchecked, long notDispatched, long attention) {

    public static ShopOrderSearch todayDeliverySearch(LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        return new ShopOrderSearch(null, null, null, now, ShopCustomerOrderStatus.RECEIVED, null, today, today, false,
            ShopOrderSort.RECENT);
    }

    public static ShopOrderSearch notDispatchedSearch(LocalDateTime now) {
        return new ShopOrderSearch(ShopOrderStatus.NOT_DISPATCHED, null, null, now, ShopCustomerOrderStatus.RECEIVED,
            null, null, null, false, ShopOrderSort.RECENT);
    }

    public static ShopOrderSearch attentionSearch(LocalDateTime now) {
        return new ShopOrderSearch(null, ShopOrderProgressFilter.ATTENTION, null, now);
    }
}

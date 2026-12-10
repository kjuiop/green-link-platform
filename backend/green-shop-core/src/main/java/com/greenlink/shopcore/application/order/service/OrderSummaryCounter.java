package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.domain.order.model.OrderSummary;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;

import java.time.LocalDateTime;

/** 주문 관리 요약·대시보드가 같은 숫자를 쓰도록 한 곳에서 센다(#1089). 호출한 쪽 트랜잭션에서 돈다 */
final class OrderSummaryCounter {

    private OrderSummaryCounter() {}

    static OrderSummary count(ShopOrderRepository orders, Long brandId, LocalDateTime now) {
        return new OrderSummary(
            orders.count(brandId, OrderSummary.todayDeliverySearch(now)),
            orders.countUnchecked(brandId),
            orders.count(brandId, OrderSummary.notDispatchedSearch(now)),
            orders.count(brandId, OrderSummary.attentionSearch(now)));
    }
}

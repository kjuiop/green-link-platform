package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.order.model.ShopDashboard;

import java.time.LocalDateTime;
import java.util.List;

/** 운영자 대시보드. 최근 주문은 목록 행과 같은 모양(연락처 없음). */
public record AdminDashboardResponse(
    long todayOrders,
    long todayPaidAmount,
    long attention,
    long orderFailed,
    long rejectedOrCancelled,
    long delayed,
    long paymentPending,
    long waiting,
    long preparing,
    long exposedProducts,
    long reverseMarginProducts,
    List<AdminOrderListResponse.Row> recentOrders,
    long todayDelivery,
    long unchecked,
    long notDispatched
) {
    public static AdminDashboardResponse from(ShopDashboard d, LocalDateTime now) {
        return new AdminDashboardResponse(d.todayOrders(), d.todayPaidAmount(), d.attention(), d.orderFailed(),
            d.rejectedOrCancelled(), d.delayed(), d.paymentPending(), d.waiting(), d.preparing(), d.exposedProducts(),
            d.reverseMarginProducts(), d.recentOrders().stream().map(o -> AdminOrderListResponse.Row.from(o, now)).toList(),
            d.work().todayDelivery(), d.work().unchecked(), d.work().notDispatched());
    }
}

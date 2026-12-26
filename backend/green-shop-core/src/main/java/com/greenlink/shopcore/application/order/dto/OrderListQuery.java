package com.greenlink.shopcore.application.order.dto;

import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;

import java.time.LocalDate;

/** 주문 관리 목록 조건(#1085). orderStatus 는 상태 탭(null=전체) */
public record OrderListQuery(ShopOrderStatus status, ShopOrderProgressFilter progress, String keyword,
                             ShopCustomerOrderStatus orderStatus, OrderChannel channel,
                             LocalDate deliveryFrom, LocalDate deliveryTo, boolean uncheckedOnly,
                             boolean evidencePendingOnly) {

    /** evidencePendingOnly(증빙 미처리만, #1200) 없이 */
    public OrderListQuery(ShopOrderStatus status, ShopOrderProgressFilter progress, String keyword,
                          ShopCustomerOrderStatus orderStatus, OrderChannel channel, LocalDate deliveryFrom,
                          LocalDate deliveryTo, boolean uncheckedOnly) {
        this(status, progress, keyword, orderStatus, channel, deliveryFrom, deliveryTo, uncheckedOnly, false);
    }

    public static OrderListQuery of(ShopOrderStatus status, ShopOrderProgressFilter progress, String keyword) {
        return new OrderListQuery(status, progress, keyword, null, null, null, null, false, false);
    }
}

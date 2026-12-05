package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customer.dto.CustomerDetailView;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.time.LocalDateTime;
import java.util.List;

public record AdminCustomerDetailResponse(Long id, String type, String name, String phone, long orderCount,
                                          long paidAmount, LocalDateTime lastOrderAt, LocalDateTime createdAt,
                                          String memo, String memoUpdatedByName, LocalDateTime memoUpdatedAt,
                                          List<AdminOrderListResponse.Row> orders) {

    public static AdminCustomerDetailResponse from(CustomerDetailView v, LocalDateTime now) {
        ShopCustomer c = v.customer();
        return new AdminCustomerDetailResponse(c.getId(), c.getType().name(), c.getName(), c.getPhone(),
            v.stats().orderCount(), v.stats().paidAmount(), c.getLastOrderAt(), c.getCreatedAt(), c.getMemo(),
            c.getMemoUpdatedByName(), c.getMemoUpdatedAt(),
            v.recentOrders().stream().map(o -> AdminOrderListResponse.Row.from(o, now)).toList());
    }
}

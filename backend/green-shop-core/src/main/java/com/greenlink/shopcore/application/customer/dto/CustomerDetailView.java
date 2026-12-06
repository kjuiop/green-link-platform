package com.greenlink.shopcore.application.customer.dto;

import com.greenlink.shopcore.domain.customer.model.CustomerOrderStats;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.util.List;

/** recentOrders: 이 고객의 주문 최신순(결제 전·만료 포함) */
public record CustomerDetailView(ShopCustomer customer, CustomerOrderStats stats, List<ShopOrder> recentOrders) {}

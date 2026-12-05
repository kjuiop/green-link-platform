package com.greenlink.shopcore.domain.customer.model;

/** 고객별 결제 주문 수·결제 합계(결제 완료 이후 상태만) */
public record CustomerOrderStats(long orderCount, long paidAmount) {
    public static final CustomerOrderStats EMPTY = new CustomerOrderStats(0, 0);
}

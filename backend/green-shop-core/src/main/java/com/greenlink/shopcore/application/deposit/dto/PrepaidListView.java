package com.greenlink.shopcore.application.deposit.dto;

import java.util.List;

/** 고객별 선수금(#1119), 잔액 큰 순 */
public record PrepaidListView(List<Row> items, long totalCount, long totalBalance) {

    public record Row(Long customerId, String customerName, long balance) {}
}

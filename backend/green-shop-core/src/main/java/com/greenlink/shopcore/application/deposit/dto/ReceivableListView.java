package com.greenlink.shopcore.application.deposit.dto;

import com.greenlink.shopcore.domain.deposit.model.OrderReceivable;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.util.List;

/** 미수 주문 목록(오래된 순) */
public record ReceivableListView(List<Row> items, long totalCount, long totalOutstanding) {

    public record Row(OrderReceivable receivable, ShopOrder order) {}
}

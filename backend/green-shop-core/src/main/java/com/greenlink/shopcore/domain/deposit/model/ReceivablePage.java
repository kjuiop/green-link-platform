package com.greenlink.shopcore.domain.deposit.model;

import java.util.List;

/** 미수 주문 한 쪽(오래된 순). totalOutstanding 은 조건 전체 합 */
public record ReceivablePage(List<OrderReceivable> items, long totalCount, long totalOutstanding) {}

package com.greenlink.core.application.order.dto;

/** replayed: 같은 고유키로 이미 만든 주문을 돌려준 경우 true */
public record IdempotentOrderResult(OrderResult order, boolean replayed) {
}

package com.greenlink.shopcore.application.order.usecase;

public interface ShopOrderExpiryUseCase {
    /** 결제 기한이 지난 결제대기 주문을 만료 처리하고 처리 건수를 돌려준다. */
    int expireOverdue();
}

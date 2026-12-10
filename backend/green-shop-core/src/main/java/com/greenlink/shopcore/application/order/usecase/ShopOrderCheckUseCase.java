package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

/** 미확인 주문 확인 처리(#1085) */
public interface ShopOrderCheckUseCase {
    ShopOrder check(ManagementActor actor, Long brandId, Long orderId);
}

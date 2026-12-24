package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.OrderListQuery;
import com.greenlink.shopcore.application.order.dto.OrderListResult;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

public interface ShopOrderManagementUseCase {
    /** 상태 탭이 접수·보류면 배송 가까운 순, 그 밖은 최신 접수순(둘 다 미확인 먼저) */
    OrderListResult list(ManagementActor actor, Long brandId, OrderListQuery query, int page, int size);
    ShopOrder get(ManagementActor actor, Long brandId, Long orderId);
    /** 주문 관리 요약 카드(#1089) */
    com.greenlink.shopcore.domain.order.model.OrderSummary summary(ManagementActor actor, Long brandId);
}

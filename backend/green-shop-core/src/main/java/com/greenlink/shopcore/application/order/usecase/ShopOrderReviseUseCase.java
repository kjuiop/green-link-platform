package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

/** 직원 접수 주문 수정(#1093) */
public interface ShopOrderReviseUseCase {
    /**
     * command 는 접수와 같은 모양(전체 값, duplicateAcknowledged 는 쓰지 않음).
     * expectedVersion: 화면이 연 시점의 주문 버전 — 다르면 다른 관리자가 먼저 고친 것
     */
    ShopOrder revise(ManagementActor actor, Long brandId, Long orderId, ReceiveOrderCommand command, Long expectedVersion);
}

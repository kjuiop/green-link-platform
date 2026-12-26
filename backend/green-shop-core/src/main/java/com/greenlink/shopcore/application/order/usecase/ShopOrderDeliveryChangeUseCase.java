package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.util.List;

/** 온우림에 발주된 주문의 배송지·빈소/호실 수정(#1196). 온우림에 먼저 반영하고 성공하면 주문에도 저장한다. */
public interface ShopOrderDeliveryChangeUseCase {

    /**
     * deliveryPlace: 화면의 배송지 한 칸(필수), addressDetail: 빈소·호실(선택).
     * expectedVersion: 화면이 연 시점의 주문 버전 — 다르면 다른 관리자가 먼저 고친 것.
     */
    DeliveryChanged changeDelivery(ManagementActor actor, Long brandId, Long orderId, String deliveryPlace,
                                   String addressDetail, Long expectedVersion);

    /** changes 가 비면 바꾼 것 없음. vendorAccepted: 꽃집이 이미 수락 — 온우림이 팩스를 다시 보내지만 전화로도 알려야 한다. */
    record DeliveryChanged(ShopOrder order, List<String> changes, boolean vendorAccepted) {}
}

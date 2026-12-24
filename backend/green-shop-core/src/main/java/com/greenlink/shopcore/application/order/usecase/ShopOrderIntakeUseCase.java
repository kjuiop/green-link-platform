package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

/** shop-admin 직원 주문 접수. 온우림으로 보내지 않는다(발주 확정은 따로). */
public interface ShopOrderIntakeUseCase {

    /**
     * 주문을 저장한다. idempotencyKey 가 같은 브랜드에 이미 있으면 새로 만들지 않고 그 주문을 돌려준다(created=false).
     */
    Result receive(ManagementActor actor, Long brandId, ReceiveOrderCommand command, String idempotencyKey);

    record Result(ShopOrder order, boolean created) {}
}

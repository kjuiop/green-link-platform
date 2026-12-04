package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

/** 결제 완료 주문을 온우림에 발주한다. */
public interface ShopOrderHandOffUseCase {

    /** 결제 완료(테스트). 슈퍼관리자 + shop.order.test-payment-enabled 일 때만. 결제 완료 후 바로 발주를 시도한다. */
    ShopOrder markPaidForTest(ManagementActor actor, Long brandId, Long orderId);

    /** 발주 실패 → 다시 시도(슈퍼관리자). */
    ShopOrder retryFailed(ManagementActor actor, Long brandId, Long orderId);

    /** 결제 완료 주문 하나를 온우림에 보낸다. 결제 완료 상태가 아니면 아무것도 안 한다. 토스 승인 후에도 이걸 부른다. */
    void handOff(Long orderId);

    /** 다음 시도 시각이 지난 결제 완료 주문을 보낸다(스케줄러). 보낸 건수. */
    int handOffDue();

    boolean testPaymentEnabled();
}

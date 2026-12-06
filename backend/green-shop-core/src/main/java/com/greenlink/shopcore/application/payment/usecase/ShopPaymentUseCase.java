package com.greenlink.shopcore.application.payment.usecase;

import com.greenlink.shopcore.application.payment.dto.PaymentConfig;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

public interface ShopPaymentUseCase {

    /** 결제창 설정. 키가 없거나 테스트·운영 키가 섞였으면 PAYMENT_NOT_CONFIGURED */
    PaymentConfig config(String slug);

    /** 결제 승인 → 결제 완료(이어서 온우림 자동 발주). 같은 결제 키로 다시 오면 그대로 성공 */
    ShopOrder confirm(String slug, String orderNo, String paymentKey, long amount, String clientKey);
}

package com.greenlink.shopcore.application.payment.port;

import com.greenlink.shopcore.application.payment.dto.PaymentApproval;

/** 결제사(토스페이먼츠). 호출은 트랜잭션 밖에서 한다. */
public interface PaymentGateway {

    /** 결제 승인. 실패하면 PaymentGatewayException */
    PaymentApproval confirm(String paymentKey, String orderId, long amount);

    /** 승인된 결제 전액 취소. 실패하면 PaymentGatewayException */
    void cancel(String paymentKey, String reason);
}

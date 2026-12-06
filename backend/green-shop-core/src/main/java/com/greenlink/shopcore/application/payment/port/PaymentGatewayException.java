package com.greenlink.shopcore.application.payment.port;

/**
 * 결제사 호출 실패. customerMessage 는 고객에게 보여도 되는 사유(카드 한도 초과 등)일 때만 있고,
 * 키·설정 오류나 결제사 장애면 null(고객에게는 일반 안내).
 */
public class PaymentGatewayException extends RuntimeException {

    private final String code;
    private final String customerMessage;

    public PaymentGatewayException(String code, String customerMessage, String detail) {
        super(code + ": " + detail);
        this.code = code;
        this.customerMessage = customerMessage;
    }

    public String code() { return code; }
    public String customerMessage() { return customerMessage; }
}

package com.greenlink.core.global.exception.shopservice;

import com.greenlink.core.global.exception.ErrorCode;

public enum ShopServiceErrorCode implements ErrorCode {

    ORDERING_COMPANY_NOT_ALLOWED(403, "SHOPSVC_001", "발주를 허용하지 않는 발주사입니다."),
    VENDOR_NOT_AVAILABLE(409, "SHOPSVC_002", "주문할 수 없는 수주업체입니다."),
    PRICE_CHANGED(409, "SHOPSVC_003", "상품 금액이 변경되었습니다. 금액을 다시 확인해주세요."),
    ORDER_NOT_FOUND(404, "SHOPSVC_004", "연동된 주문을 찾을 수 없습니다."),
    EXTERNAL_REF_CONFLICT(409, "SHOPSVC_005", "이미 다른 발주사로 등록된 외부 참조값입니다."),
    ORDER_RULE_VIOLATED(400, "SHOPSVC_006", "발주 규칙에 맞지 않습니다. (장소·보내는 이 필수, 결혼식은 사진 예약발송 시각 필수)");

    private final int status;
    private final String code;
    private final String message;

    ShopServiceErrorCode(int status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    @Override public int getStatus() { return status; }
    @Override public String getCode() { return code; }
    @Override public String getMessage() { return message; }
}

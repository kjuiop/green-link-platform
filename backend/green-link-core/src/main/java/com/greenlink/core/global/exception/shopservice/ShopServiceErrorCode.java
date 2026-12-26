package com.greenlink.core.global.exception.shopservice;

import com.greenlink.core.global.exception.ErrorCode;

public enum ShopServiceErrorCode implements ErrorCode {

    ORDERING_COMPANY_NOT_ALLOWED(403, "SHOPSVC_001", "발주를 허용하지 않는 발주사입니다."),
    VENDOR_NOT_AVAILABLE(409, "SHOPSVC_002", "주문할 수 없는 수주업체입니다."),
    PRICE_CHANGED(409, "SHOPSVC_003", "상품 금액이 변경되었습니다. 금액을 다시 확인해주세요."),
    ORDER_NOT_FOUND(404, "SHOPSVC_004", "연동된 주문을 찾을 수 없습니다."),
    EXTERNAL_REF_CONFLICT(409, "SHOPSVC_005", "이미 다른 발주사로 등록된 외부 참조값입니다."),
    ORDER_NOT_REJECTED(409, "SHOPSVC_006", "수주거절된 주문만 다른 수주업체로 다시 발주할 수 있습니다."),
    VENDOR_PRODUCT_MISSING(409, "SHOPSVC_007", "선택한 수주업체에 같은 상품이 없습니다."),
    SAME_VENDOR(409, "SHOPSVC_008", "지금 수주업체와 같은 곳입니다."),
    ORDER_NOT_EDITABLE(409, "SHOPSVC_009", "배송완료·취소된 주문은 배송지를 바꿀 수 없습니다.");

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

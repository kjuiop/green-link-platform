package com.greenlink.shopcore.global.exception;

public class ShopBusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public ShopBusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /** 같은 오류 코드에 상황별 안내 문구(예: 토스가 준 결제 거절 사유)를 쓴다 */
    public ShopBusinessException(ErrorCode errorCode, String message) {
        super(message == null || message.isBlank() ? errorCode.getMessage() : message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}

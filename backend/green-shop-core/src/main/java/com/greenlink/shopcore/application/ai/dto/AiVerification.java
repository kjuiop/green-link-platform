package com.greenlink.shopcore.application.ai.dto;

import com.greenlink.shopcore.global.exception.ShopErrorCode;

/** 키 확인 호출 결과. 실패해도 키 자체는 저장될 수 있어 예외 대신 값으로 전달한다. */
public record AiVerification(boolean ok, String code, String message) {

    public static AiVerification success() {
        return new AiVerification(true, null, null);
    }

    public static AiVerification failure(ShopErrorCode errorCode) {
        return new AiVerification(false, errorCode.getCode(), errorCode.getMessage());
    }
}

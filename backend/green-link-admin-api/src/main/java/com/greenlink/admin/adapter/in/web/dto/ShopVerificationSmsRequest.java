package com.greenlink.admin.adapter.in.web.dto;

/** shop 고객 휴대폰 인증 문자. 형식 검증은 유스케이스가 한다. */
public record ShopVerificationSmsRequest(String brandName, String phone, String code) {
}

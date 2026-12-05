package com.greenlink.shop.security;

import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;

import java.time.Instant;

/** 회원 토큰 주체. 권한은 SCOPE_CUSTOMER 하나(관리자 API 접근 불가). issuedAt 은 토큰 발급 시각. */
public record ShopCustomerPrincipal(Long customerId, Long brandId, Instant issuedAt) {

    public CustomerToken toToken() {
        return new CustomerToken(customerId, brandId, issuedAt);
    }
}

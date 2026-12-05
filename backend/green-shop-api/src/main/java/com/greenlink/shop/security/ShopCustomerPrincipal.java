package com.greenlink.shop.security;

/** 회원 토큰 주체. 권한은 SCOPE_CUSTOMER 하나(관리자 API 접근 불가). */
public record ShopCustomerPrincipal(Long customerId, Long brandId) {
}

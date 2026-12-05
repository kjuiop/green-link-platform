package com.greenlink.shopcore.application.customerauth.port;

/** 회원 토큰. 관리자 토큰과 권한이 섞이지 않게 따로 발급한다. */
public interface CustomerTokenIssuer {
    String issueCustomer(Long customerId, Long brandId);
}

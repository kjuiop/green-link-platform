package com.greenlink.shopcore.domain.customer.model;

/** GUEST: 주문서의 보내는 분 휴대폰으로만 아는 고객. MEMBER: 가입(일반 가입·카카오 간편로그인)한 고객 — 같은 휴대폰 비회원 기록을 전환한다. */
public enum ShopCustomerType {
    GUEST,
    MEMBER
}

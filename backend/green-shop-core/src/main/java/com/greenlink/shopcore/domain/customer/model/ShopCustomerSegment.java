package com.greenlink.shopcore.domain.customer.model;

/**
 * 거래처 성격(#1095). 가입 여부(ShopCustomerType)와는 별개 — 직원이 정한다. 기존 고객은 PERSONAL.
 */
public enum ShopCustomerSegment {
    PERSONAL("개인"),
    BUSINESS("기업"),
    FLORIST("화원");

    private final String label;

    ShopCustomerSegment(String label) { this.label = label; }

    public String label() { return label; }
}

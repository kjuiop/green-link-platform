package com.greenlink.shopcore.domain.customer.model;

/**
 * 거래처 성격(#1095). 가입 여부(ShopCustomerType)와는 별개 — 직원이 정한다. 기존 고객은 PERSONAL.
 */
public enum ShopCustomerSegment {
    PERSONAL("개인", true),
    BUSINESS("기업", true),
    /**
     * #1138 삭제(새로 고를 수 없다). 1138 SQL 로 BUSINESS 전환 전 기존 행을 읽기 위해서만 남긴다.
     */
    FLORIST("화원", false);

    private final String label;
    private final boolean selectable;

    ShopCustomerSegment(String label, boolean selectable) {
        this.label = label;
        this.selectable = selectable;
    }

    public String label() { return label; }

    public boolean selectable() { return selectable; }
}

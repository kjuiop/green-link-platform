package com.greenlink.shopcore.domain.point.model;

/** 자체 상품 적립정책(#1207) */
public enum ProductPointPolicy {
    /** 고객 기본 적립률 사용(기본) */
    CUSTOMER_RATE,
    /** 상품 적립률(0~100%) — 고객률보다 먼저 */
    PRODUCT_RATE,
    /** 적립 제외(0%) */
    EXCLUDED
}

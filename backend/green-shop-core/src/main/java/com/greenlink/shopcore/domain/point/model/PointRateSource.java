package com.greenlink.shopcore.domain.point.model;

/** 주문 줄에 적용된 적립률의 출처(#1207) */
public enum PointRateSource {
    /** 상품 적립률 */
    PRODUCT,
    /** 상품 적립 제외(0%) */
    EXCLUDED,
    /** 고객 기본 적립률 */
    CUSTOMER,
    /** 브랜드 기본 적립률(고객률 미설정, #1213) */
    BRAND,
    /** 고객률·브랜드 기본 적립률 모두 미설정(0%) — 0%로 정한 것과 구분 */
    NONE
}

package com.greenlink.shopcore.domain.order.model;

/** 주문 목록 정렬(#1085). 둘 다 미확인 주문이 먼저. */
public enum ShopOrderSort {
    /** 최신 접수순 */
    RECENT,
    /** 배송일시 가까운 순(급한 주문 먼저) */
    DELIVERY_SOON
}

package com.greenlink.shopcore.domain.order.model;

/** 주문이 들어온 경로. AI_FLOWER 는 고객이 직접 주문·결제한 것, 나머지는 직원이 shop-admin 에서 접수한 것. */
public enum OrderChannel {
    PHONE,
    SMS,
    KAKAO,
    SHOP,
    AI_FLOWER,
    OTHER
}

package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/** 운영자 주문 검색 조건. 모두 선택(null 이면 조건 없음), 함께 쓰면 AND. now 는 지연 판정 기준 시각. */
public record ShopOrderSearch(ShopOrderStatus status, ShopOrderProgressFilter progress, String keyword, LocalDateTime now) {
}

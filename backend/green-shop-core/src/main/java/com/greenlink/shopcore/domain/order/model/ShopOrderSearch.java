package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 운영자 주문 검색 조건. 모두 선택(null 이면 조건 없음), 함께 쓰면 AND. now 는 지연 판정 기준 시각.
 * keyword 는 주문번호·주문자명·주문자 전화·받는 분·장소명 부분 일치. 배송일은 [deliveryFrom 00:00, deliveryTo 다음날 00:00).
 * 정렬은 언제나 미확인 먼저, 그다음 sort(null 이면 최신 접수순).
 * evidencePendingOnly: 증빙 미처리만(#1200) — 발행완료·발행 불필요가 아니고 취소되지 않은 주문.
 */
public record ShopOrderSearch(ShopOrderStatus status, ShopOrderProgressFilter progress, String keyword, LocalDateTime now,
                              ShopCustomerOrderStatus orderStatus, OrderChannel channel,
                              LocalDate deliveryFrom, LocalDate deliveryTo, boolean uncheckedOnly, ShopOrderSort sort,
                              boolean evidencePendingOnly) {

    public ShopOrderSearch(ShopOrderStatus status, ShopOrderProgressFilter progress, String keyword, LocalDateTime now,
                           ShopCustomerOrderStatus orderStatus, OrderChannel channel, LocalDate deliveryFrom,
                           LocalDate deliveryTo, boolean uncheckedOnly, ShopOrderSort sort) {
        this(status, progress, keyword, now, orderStatus, channel, deliveryFrom, deliveryTo, uncheckedOnly, sort, false);
    }

    /** 대시보드 등 기본 조건(최신 접수순) */
    public ShopOrderSearch(ShopOrderStatus status, ShopOrderProgressFilter progress, String keyword, LocalDateTime now) {
        this(status, progress, keyword, now, null, null, null, null, false, ShopOrderSort.RECENT);
    }
}

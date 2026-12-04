package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/**
 * 주문 상세. receiverPhone 은 선택(비면 null) — 배송 완료 사진은 주문자 휴대폰으로 보낸다.
 * placeName·sido·sigungu·eventKind·memo 는 온우림 발주(장소명·지역·행사 종류·요청 사항)에 넘길 값이다.
 */
public record ShopOrderDetails(String ordererName, String ordererPhone, String receiverName, String receiverPhone,
                               String deliveryAddress, String deliveryAddressDetail, LocalDateTime deliveryAt,
                               String ribbonLeft, String ribbonRight, String placeName, String sido, String sigungu,
                               String eventKind, String memo) {

    /** 행사 정보 없이 만드는 주문(기존 호출). */
    public ShopOrderDetails(String ordererName, String ordererPhone, String receiverName, String receiverPhone,
                            String deliveryAddress, String deliveryAddressDetail, LocalDateTime deliveryAt,
                            String ribbonLeft, String ribbonRight) {
        this(ordererName, ordererPhone, receiverName, receiverPhone, deliveryAddress, deliveryAddressDetail,
            deliveryAt, ribbonLeft, ribbonRight, null, null, null, null, null);
    }
}

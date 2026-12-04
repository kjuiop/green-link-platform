package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/**
 * 주문 상세. receiverPhone 은 선택(비면 null) — 배송 완료 사진은 주문자 휴대폰으로 보낸다.
 * placeName·sido·sigungu·eventKind 는 온우림 발주 필수값이라 주문에서도 필수, memo 는 선택(꽃집 요청 사항).
 */
public record ShopOrderDetails(String ordererName, String ordererPhone, String receiverName, String receiverPhone,
                               String deliveryAddress, String deliveryAddressDetail, LocalDateTime deliveryAt,
                               String ribbonLeft, String ribbonRight, String placeName, String sido, String sigungu,
                               String eventKind, String memo) {
}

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

    /**
     * 화면에 보이는 '배송지' 한 칸(#1192). 직원 접수는 배송지를 주소 칸에만 저장하고, 예전 주문·AI flower 주문은
     * 장소명·주소가 따로 있어 이어 붙인다(한쪽이 다른 쪽을 포함하면 긴 쪽 하나). 둘 다 없으면 null.
     */
    public String deliveryPlace() {
        String place = placeName == null ? "" : placeName.strip();
        String address = deliveryAddress == null ? "" : deliveryAddress.strip();
        if (place.isEmpty()) return address.isEmpty() ? null : address;
        if (address.isEmpty() || address.contains(place)) return address.isEmpty() ? place : address;
        if (place.contains(address)) return place;
        return place + " " + address;
    }
}

package com.greenlink.shopcore.application.order.dto;

import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;

import java.time.LocalDateTime;
import java.util.List;

public record PlaceOrderCommand(String ordererName, String ordererPhone, String receiverName, String receiverPhone,
                                String deliveryAddress, String deliveryAddressDetail, LocalDateTime deliveryAt,
                                String ribbonLeft, String ribbonRight, String placeName, String sido,
                                String sigungu, String eventKind, String memo, List<Line> items) {

    public record Line(Long productId, int quantity) {}

    public ShopOrderDetails toDetails() {
        return new ShopOrderDetails(ordererName, ordererPhone, receiverName, receiverPhone,
            deliveryAddress, deliveryAddressDetail, deliveryAt, ribbonLeft, ribbonRight, placeName, sido, sigungu,
            eventKind, memo);
    }
}

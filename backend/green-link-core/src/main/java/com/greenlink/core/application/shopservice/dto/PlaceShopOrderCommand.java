package com.greenlink.core.application.shopservice.dto;

import java.util.List;

public record PlaceShopOrderCommand(
        String externalRef,
        Long orderingCompanyId,
        Long vendorCompanyId,
        List<Item> items,
        Long expectedTotalAmount,
        String sido,
        String sigungu,
        String deliveryDate,
        String deliveryTimeType,
        String deliveryTimeHour,
        String deliveryTimeMinute,
        String deliveryTimeCustom,
        String address,
        String addressDetail,
        String eventType,
        String placeName,
        String roomName,
        String eventInfo,
        String ribbonLeft,
        String ribbonRight,
        String ribbonExtras,
        String ordererName,
        String ordererPhone,
        String recipientName,
        String recipientPhone,
        boolean sendPhotoToOrderer,
        boolean sendPhotoToRecipient,
        String messageSchedule,
        String scheduledMessageHour,
        String scheduledMessageMinute,
        String vendorMemo
) {
    public record Item(Long productId, int quantity) {}
}

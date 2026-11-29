package com.greenlink.core.application.order.dto;

import java.util.List;

public record CreateOrderCommand(
        Long vendorId,
        Long orderingCompanyId,
        Long productId,
        String productName,
        int quantity,
        long amount,
        List<OrderItemCommand> items,
        Long extraCost,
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
        String adminMemo,
        String vendorMemo
) {
}

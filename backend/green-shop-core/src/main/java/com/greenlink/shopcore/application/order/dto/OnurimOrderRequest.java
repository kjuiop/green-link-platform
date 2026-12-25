package com.greenlink.shopcore.application.order.dto;

import java.util.List;

/** 온우림 POST /internal/shop/orders 본문. 값은 온우림 표기(정식 시도명·장례식/결혼식/기타·배송시간 형식)로 바꾼 뒤다. */
public record OnurimOrderRequest(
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
    String ribbonLeft,
    String ribbonRight,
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

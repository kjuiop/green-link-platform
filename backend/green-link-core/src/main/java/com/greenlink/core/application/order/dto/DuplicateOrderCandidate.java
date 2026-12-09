package com.greenlink.core.application.order.dto;

import java.util.List;

/** 비슷한 기존 주문. matched 는 일치한 항목 이름(받는 분·주문자 전화·장소·상품·리본 문구). */
public record DuplicateOrderCandidate(
        Long id,
        String orderNumber,
        String status,
        String deliveryDate,
        String deliveryTimeType,
        String deliveryTimeHour,
        String deliveryTimeMinute,
        String deliveryTimeCustom,
        String recipientName,
        String placeName,
        String address,
        String productName,
        String ribbonRight,
        List<String> matched
) {
}

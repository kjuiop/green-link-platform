package com.greenlink.core.application.shopservice.dto;

public record ShopOrderResult(
        Long orderId,
        String orderNumber,
        String status,
        long totalAmount,
        boolean alreadyExisted
) {}

package com.greenlink.core.application.shopservice.dto;

public record ShopOrderStatusResult(
        Long orderId,
        String orderNumber,
        String status,
        long totalAmount,
        String vendorCompanyName,
        String acceptedAt,
        String completedAt
) {}

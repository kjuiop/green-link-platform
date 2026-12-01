package com.greenlink.core.application.shopservice.dto;

public record ShopProductResult(
        Long id,
        String name,
        long price,
        String category,
        int sortOrder,
        String memo
) {}

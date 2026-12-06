package com.greenlink.core.application.product.dto;

/**
 * sizeClass: 관엽 크기 분류(자체상품은 자기 값, 기본상품 복사본은 기본상품 값), 관엽이 아니거나 미분류면 null.
 * priceBand: 가격대(PriceBand 이름, 발주 화면 가격 = 상품 가격 + 수주사 수수료 기준), 관엽·분재는 null.
 * priceCeiling: 분재가 들어가는 가장 낮은 가격 상한(같은 기준), 분재가 아니거나 모든 상한보다 비싸면 null.
 */
public record VendorProductResult(
        Long id,
        String name,
        long price,
        String memo,
        int sortOrder,
        boolean enabled,
        Long baseProductId,
        Long basePrice,
        String createdAt,
        String category,
        String sizeClass,
        String priceBand,
        Long priceCeiling) {}

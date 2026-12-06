package com.greenlink.core.application.product.dto;

/** sizeClass: 관엽 크기 분류(ProductSize 이름), 관엽이 아니거나 미분류면 null */
public record BaseProductResult(Long id, String name, long price, String memo, String createdAt, int sortOrder,
                                String category, String sizeClass) {}

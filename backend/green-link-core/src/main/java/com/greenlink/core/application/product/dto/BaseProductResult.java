package com.greenlink.core.application.product.dto;

/**
 * sizeClass: 관엽 크기 분류(ProductSize 이름), 관엽이 아니거나 미분류면 null.
 * priceBand·priceCeiling: 기본가 기준 가격대(관엽·분재 제외)·분재 최저 상한 — 발주 화면은 수수료가 더해져 수주사마다 다를 수 있다.
 */
public record BaseProductResult(Long id, String name, long price, String memo, String createdAt, int sortOrder,
                                String category, String sizeClass, String priceBand, Long priceCeiling) {}

package com.greenlink.core.domain.product.model;

/**
 * 업체 검색의 분류 조건. 셋 중 하나만 쓴다(없으면 이 객체 대신 null).
 * size: 관엽 크기(미분류 포함), band: 가격대, ceiling: 분재 가격 상한. 가격 조건은 발주 화면 가격(상품 가격 + 수주사 수수료) 기준.
 */
public record ProductFilter(ProductSizeFilter size, PriceBand band, Long ceiling) {

    public ProductFilter {
        int count = (size != null ? 1 : 0) + (band != null ? 1 : 0) + (ceiling != null ? 1 : 0);
        if (count > 1) {
            throw new IllegalArgumentException("크기·가격대·가격 상한은 하나만 고를 수 있습니다.");
        }
        if (ceiling != null) {
            PriceCeiling.require(ceiling);
        }
    }

    /** 요청 값으로 만든다. 모두 비었으면 null. 모르는 값이면 IllegalArgumentException */
    public static ProductFilter parse(String sizeClass, String priceBand, Long priceCeiling) {
        ProductSizeFilter size = ProductSizeFilter.parse(sizeClass);
        PriceBand band = priceBand == null || priceBand.isBlank() ? null : PriceBand.valueOf(priceBand);
        if (size == null && band == null && priceCeiling == null) {
            return null;
        }
        return new ProductFilter(size, band, priceCeiling);
    }

    public static ProductFilter ofSize(ProductSizeFilter size) {
        return size == null ? null : new ProductFilter(size, null, null);
    }
}

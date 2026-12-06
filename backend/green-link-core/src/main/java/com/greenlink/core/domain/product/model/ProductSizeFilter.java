package com.greenlink.core.domain.product.model;

/**
 * 업체 검색의 크기 분류 조건. size 가 null 이면 "미분류"(관엽인데 분류가 없는 기본상품).
 * 조건 자체가 없으면 이 객체 대신 null 을 쓴다.
 */
public record ProductSizeFilter(ProductSize size) {

    public static final String UNCLASSIFIED = "UNCLASSIFIED";

    /** null·빈 값은 조건 없음(null), UNCLASSIFIED 는 미분류, 나머지는 분류 이름. 모르는 값이면 IllegalArgumentException. */
    public static ProductSizeFilter parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        if (UNCLASSIFIED.equals(raw)) {
            return new ProductSizeFilter(null);
        }
        return new ProductSizeFilter(ProductSize.valueOf(raw));
    }

    public boolean unclassified() {
        return size == null;
    }
}

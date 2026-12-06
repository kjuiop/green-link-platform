package com.greenlink.core.domain.product.model;

/**
 * 상품 관리 목록의 종류 조건. category 가 있으면 그 종류만, noneOnly 면 종류 미지정만(둘 다 없으면 이 객체 대신 null).
 */
public record ProductCategoryFilter(ProductCategory category, boolean noneOnly) {

    public static final String NONE = "NONE";

    public ProductCategoryFilter {
        if (category != null && noneOnly) {
            throw new IllegalArgumentException("종류와 종류 미지정은 함께 고를 수 없습니다.");
        }
    }

    /** 요청 값(종류 이름 또는 NONE)으로 만든다. 비었으면 null, 모르는 값이면 IllegalArgumentException */
    public static ProductCategoryFilter parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (NONE.equals(value)) {
            return new ProductCategoryFilter(null, true);
        }
        return new ProductCategoryFilter(ProductCategory.valueOf(value), false);
    }

    public static ProductCategory categoryOf(ProductCategoryFilter filter) {
        return filter == null ? null : filter.category();
    }

    public static boolean noneOnlyOf(ProductCategoryFilter filter) {
        return filter != null && filter.noneOnly();
    }
}

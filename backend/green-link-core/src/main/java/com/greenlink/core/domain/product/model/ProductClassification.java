package com.greenlink.core.domain.product.model;

/** 화면용 분류 값 계산(가격대·분재 상한). 가격은 호출자가 정한 기준(발주 화면 가격 또는 기본가). */
public final class ProductClassification {

    private ProductClassification() {}

    public static String priceBand(ProductCategory category, long price) {
        return PriceBand.appliesTo(category) ? PriceBand.of(price).name() : null;
    }

    public static Long priceCeiling(ProductCategory category, long price) {
        return PriceCeiling.appliesTo(category) ? PriceCeiling.lowestFor(price) : null;
    }
}

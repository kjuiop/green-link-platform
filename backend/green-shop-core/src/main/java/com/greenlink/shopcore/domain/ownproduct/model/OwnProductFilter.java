package com.greenlink.shopcore.domain.ownproduct.model;

/** 자체 상품 목록 조건. 값이 null 이면 그 조건은 보지 않는다. priceBand 는 {@link OwnProduct#priceBand(long)} 값 */
public record OwnProductFilter(OwnProductCategory category, Integer priceBand, Boolean active, String keyword) {
    public static final OwnProductFilter ALL = new OwnProductFilter(null, null, null, null);
}

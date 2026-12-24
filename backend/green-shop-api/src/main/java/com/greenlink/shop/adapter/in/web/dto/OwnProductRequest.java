package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;

/** 자체 상품 등록·수정(#1099). 길이·범위 검증은 도메인({@link OwnProduct})이 한다 */
public record OwnProductRequest(String code, String name, OwnProductCategory category, String spec, Long salePrice,
                                Long cost, String memo) {
    public OwnProduct.Fields toFields() {
        return new OwnProduct.Fields(code, name, category, spec, salePrice, cost, memo);
    }
}

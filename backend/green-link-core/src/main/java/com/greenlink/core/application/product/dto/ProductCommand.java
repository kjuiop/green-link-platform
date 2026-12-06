package com.greenlink.core.application.product.dto;

import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductSize;

/** sizeClass: 기본상품 관엽만 쓴다(수주사 상품은 무시) */
public record ProductCommand(String name, long price, String memo, int sortOrder, ProductCategory category,
                             ProductSize sizeClass) {

    public ProductCommand(String name, long price, String memo, int sortOrder, ProductCategory category) {
        this(name, price, memo, sortOrder, category, null);
    }
}

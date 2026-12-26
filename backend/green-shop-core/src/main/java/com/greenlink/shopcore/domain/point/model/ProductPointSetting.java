package com.greenlink.shopcore.domain.point.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

/** 자체 상품의 적립정책·상품 적립률(만분율, PRODUCT_RATE 일 때만) */
public record ProductPointSetting(Long productId, ProductPointPolicy policy, Integer rateBp) {

    public static ProductPointSetting defaultFor(Long productId) {
        return new ProductPointSetting(productId, ProductPointPolicy.CUSTOMER_RATE, null);
    }

    /** 검증한 값 — PRODUCT_RATE 는 적립률 필수, 그 밖에는 적립률을 지운다 */
    public static ProductPointSetting of(Long productId, ProductPointPolicy policy, Integer rateBp) {
        ProductPointPolicy p = policy == null ? ProductPointPolicy.CUSTOMER_RATE : policy;
        if (p == ProductPointPolicy.PRODUCT_RATE) {
            if (rateBp == null) {
                throw new ShopBusinessException(ShopErrorCode.POINT_RATE_INVALID);
            }
            PointRate.requireValid(rateBp);
            return new ProductPointSetting(productId, p, rateBp);
        }
        return new ProductPointSetting(productId, p, null);
    }
}

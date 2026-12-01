package com.greenlink.core.application.shopservice.dto;

import java.util.List;

public record ShopCatalogProductPage(List<Item> items, Long nextAfterId) {

    /** price는 상품가 + 수주사 수수료(수수료 금액 자체는 노출하지 않는다). */
    public record Item(Long productId, Long vendorCompanyId, String name, long price, boolean enabled,
                       boolean deleted, boolean vendorAvailable, String category, int sortOrder, String memo) {}
}

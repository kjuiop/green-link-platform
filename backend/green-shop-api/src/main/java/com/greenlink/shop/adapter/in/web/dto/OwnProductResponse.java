package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage;

import java.time.LocalDateTime;
import java.util.List;

public record OwnProductResponse(Long id, String code, String name, OwnProductCategory category, String categoryLabel,
                                 String spec, long salePrice, Long cost, String memo, boolean active, int priceBand,
                                 LocalDateTime createdAt, LocalDateTime updatedAt, String updatedByName) {

    public static OwnProductResponse from(OwnProduct p) {
        return new OwnProductResponse(p.getId(), p.getCode(), p.getName(), p.getCategory(), p.getCategory().label(),
            p.getSpec(), p.getSalePrice(), p.getCost(), p.getMemo(), p.isActive(), p.getPriceBand(), p.getCreatedAt(),
            p.getUpdatedAt(), p.getUpdatedByName());
    }

    public record ListResponse(List<OwnProductResponse> items, long total, int page, int size) {
        public static ListResponse from(OwnProductPage page) {
            return new ListResponse(page.items().stream().map(OwnProductResponse::from).toList(), page.total(),
                page.page(), page.size());
        }
    }
}

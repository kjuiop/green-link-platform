package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.UnaryOperator;

public record OwnProductResponse(Long id, String code, String name, OwnProductCategory category, String categoryLabel,
                                 String spec, long salePrice, Long cost, String memo, boolean active, int priceBand,
                                 LocalDateTime createdAt, LocalDateTime updatedAt, String updatedByName,
                                 String photoUrl) {

    /** photoUrl: 사진 key → 주소(#1103, 저장소 포트) */
    public static OwnProductResponse from(OwnProduct p, UnaryOperator<String> photoUrl) {
        return new OwnProductResponse(p.getId(), p.getCode(), p.getName(), p.getCategory(), p.getCategory().label(),
            p.getSpec(), p.getSalePrice(), p.getCost(), p.getMemo(), p.isActive(), p.getPriceBand(), p.getCreatedAt(),
            p.getUpdatedAt(), p.getUpdatedByName(), photoUrl.apply(p.getPhotoKey()));
    }

    public record ListResponse(List<OwnProductResponse> items, long total, int page, int size) {
        public static ListResponse from(OwnProductPage page, UnaryOperator<String> photoUrl) {
            return new ListResponse(page.items().stream().map(p -> OwnProductResponse.from(p, photoUrl)).toList(),
                page.total(), page.page(), page.size());
        }
    }
}

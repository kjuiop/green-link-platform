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
                                 String photoUrl, String pointPolicy, java.math.BigDecimal pointRate) {

    /** photoUrl: 사진 key → 주소(#1103, 저장소 포트) */
    public static OwnProductResponse from(OwnProduct p, UnaryOperator<String> photoUrl) {
        return from(p, photoUrl, null);
    }

    /** point: 적립정책(#1207) — 없으면 고객률 사용 */
    public static OwnProductResponse from(OwnProduct p, UnaryOperator<String> photoUrl,
                                          com.greenlink.shopcore.domain.point.model.ProductPointSetting point) {
        var policy = point == null ? com.greenlink.shopcore.domain.point.model.ProductPointPolicy.CUSTOMER_RATE
            : point.policy();
        return new OwnProductResponse(p.getId(), p.getCode(), p.getName(), p.getCategory(), p.getCategory().label(),
            p.getSpec(), p.getSalePrice(), p.getCost(), p.getMemo(), p.isActive(), p.getPriceBand(), p.getCreatedAt(),
            p.getUpdatedAt(), p.getUpdatedByName(), photoUrl.apply(p.getPhotoKey()), policy.name(),
            point == null ? null : com.greenlink.shopcore.domain.point.model.PointRate.toPercent(point.rateBp()));
    }

    /** 적립정책(#1207) */
    public record PointPolicy(Long productId, String pointPolicy, java.math.BigDecimal pointRate) {
        public static PointPolicy from(com.greenlink.shopcore.domain.point.model.ProductPointSetting s) {
            return new PointPolicy(s.productId(), s.policy().name(),
                com.greenlink.shopcore.domain.point.model.PointRate.toPercent(s.rateBp()));
        }
    }

    public record ListResponse(List<OwnProductResponse> items, long total, int page, int size) {
        public static ListResponse from(OwnProductPage page, UnaryOperator<String> photoUrl) {
            return from(page, photoUrl, java.util.Map.of());
        }

        public static ListResponse from(OwnProductPage page, UnaryOperator<String> photoUrl,
                                        java.util.Map<Long, com.greenlink.shopcore.domain.point.model.ProductPointSetting> points) {
            return new ListResponse(page.items().stream()
                .map(p -> OwnProductResponse.from(p, photoUrl, points.get(p.getId()))).toList(),
                page.total(), page.page(), page.size());
        }
    }
}

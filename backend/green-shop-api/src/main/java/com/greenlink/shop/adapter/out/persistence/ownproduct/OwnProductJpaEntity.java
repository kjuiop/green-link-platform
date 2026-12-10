package com.greenlink.shop.adapter.out.persistence.ownproduct;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** 브랜드 자체 상품(#1099). 코드는 선택 — 비어 있으면 NULL 이라 유니크에 걸리지 않는다 */
@Entity
@Table(name = "shop_own_products",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_own_products_brand_code", columnNames = {"brand_id", "code"}),
    indexes = @Index(name = "idx_shop_own_products_brand_active", columnList = "brand_id, active, name"))
public class OwnProductJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(length = OwnProduct.CODE_MAX)
    private String code;

    @Column(nullable = false, length = OwnProduct.NAME_MAX)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, columnDefinition = "VARCHAR(30) NOT NULL")
    private OwnProductCategory category;

    @Column(length = OwnProduct.SPEC_MAX)
    private String spec;

    @Column(name = "sale_price", nullable = false)
    private long salePrice;

    private Long cost;

    @Column(length = OwnProduct.MEMO_MAX)
    private String memo;

    @Column(nullable = false)
    private boolean active;

    /** 판매가로 계산한 가격대(만원 단위, 필터용) */
    @Column(name = "price_band", nullable = false)
    private int priceBand;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "updated_by_name", length = 50)
    private String updatedByName;

    /** 대표 사진 저장 key(#1103) */
    @Column(name = "photo_key", length = 300)
    private String photoKey;

    protected OwnProductJpaEntity() {}

    static OwnProductJpaEntity from(OwnProduct p) {
        OwnProductJpaEntity e = new OwnProductJpaEntity();
        e.id = p.getId();
        e.brandId = p.getBrandId();
        e.apply(p);
        e.createdAt = p.getCreatedAt();
        return e;
    }

    void apply(OwnProduct p) {
        code = p.getCode();
        name = p.getName();
        category = p.getCategory();
        spec = p.getSpec();
        salePrice = p.getSalePrice();
        cost = p.getCost();
        memo = p.getMemo();
        active = p.isActive();
        priceBand = p.getPriceBand();
        updatedAt = p.getUpdatedAt();
        updatedByName = p.getUpdatedByName();
        photoKey = p.getPhotoKey();
    }

    OwnProduct toDomain() {
        return OwnProduct.restore(id, brandId, code, name, category, spec, salePrice, cost, memo, active, createdAt,
            updatedAt, updatedByName, photoKey);
    }
}

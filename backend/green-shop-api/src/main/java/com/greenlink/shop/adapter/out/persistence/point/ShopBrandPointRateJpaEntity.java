package com.greenlink.shop.adapter.out.persistence.point;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** 브랜드 기본 적립률(#1213) — 브랜드당 1행, rate_bp 만분율(null = 미설정) */
@Entity
@Table(name = "shop_brand_point_rates")
public class ShopBrandPointRateJpaEntity {

    @Id
    @Column(name = "brand_id")
    private Long brandId;

    @Column(name = "rate_bp")
    private Integer rateBp;

    @Column(name = "updated_by_name", length = 50)
    private String updatedByName;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ShopBrandPointRateJpaEntity() {}

    ShopBrandPointRateJpaEntity(Long brandId) {
        this.brandId = brandId;
    }

    void change(Integer rateBp, String updatedByName, LocalDateTime now) {
        this.rateBp = rateBp;
        this.updatedByName = updatedByName;
        this.updatedAt = now;
    }

    Integer getRateBp() { return rateBp; }
}

package com.greenlink.shop.adapter.out.persistence.point;

import com.greenlink.shopcore.domain.point.model.ProductPointPolicy;
import com.greenlink.shopcore.domain.point.model.ProductPointSetting;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** 자체 상품 적립정책(#1207) — 상품당 1행. 행이 없으면 고객률 사용. 상품을 중지·삭제해도 지난 주문은 주문 스냅샷을 쓴다 */
@Entity
@Table(name = "shop_own_product_point_settings",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_own_product_point_settings_product", columnNames = "product_id"))
public class ShopOwnProductPointSettingJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductPointPolicy policy;

    @Column(name = "rate_bp")
    private Integer rateBp;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ShopOwnProductPointSettingJpaEntity() {}

    ShopOwnProductPointSettingJpaEntity(Long brandId, Long productId) {
        this.brandId = brandId;
        this.productId = productId;
    }

    void change(ProductPointSetting s, LocalDateTime now) {
        policy = s.policy();
        rateBp = s.rateBp();
        updatedAt = now;
    }

    ProductPointSetting toDomain() {
        return new ProductPointSetting(productId, policy, rateBp);
    }
}

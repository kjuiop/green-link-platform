package com.greenlink.shop.adapter.out.persistence.point;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** 고객 기본 적립률(#1207) — 고객당 1행, rate_bp 만분율(null = 미설정) */
@Entity
@Table(name = "shop_customer_point_rates",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_customer_point_rates_customer", columnNames = "customer_id"))
public class ShopCustomerPointRateJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "rate_bp")
    private Integer rateBp;

    @Column(name = "updated_by_name", length = 50)
    private String updatedByName;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ShopCustomerPointRateJpaEntity() {}

    ShopCustomerPointRateJpaEntity(Long brandId, Long customerId) {
        this.brandId = brandId;
        this.customerId = customerId;
    }

    void change(Integer rateBp, String updatedByName, LocalDateTime now) {
        this.rateBp = rateBp;
        this.updatedByName = updatedByName;
        this.updatedAt = now;
    }

    Long getCustomerId() { return customerId; }
    Integer getRateBp() { return rateBp; }
}

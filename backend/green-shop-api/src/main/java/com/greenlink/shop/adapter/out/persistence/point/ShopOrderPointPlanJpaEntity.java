package com.greenlink.shop.adapter.out.persistence.point;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** 주문 예상 포인트(#1207) — 주문당 1행, 줄은 shop_order_point_lines */
@Entity
@Table(name = "shop_order_point_plans",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_order_point_plans_order", columnNames = "order_id"))
public class ShopOrderPointPlanJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "expected_points", nullable = false)
    private long expectedPoints;

    @Column(nullable = false, length = 64)
    private String signature;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected ShopOrderPointPlanJpaEntity() {}

    ShopOrderPointPlanJpaEntity(Long orderId, Long brandId) {
        this.orderId = orderId;
        this.brandId = brandId;
    }

    void change(Long customerId, long expectedPoints, String signature, LocalDateTime now) {
        this.customerId = customerId;
        this.expectedPoints = expectedPoints;
        this.signature = signature;
        this.updatedAt = now;
    }

    Long getOrderId() { return orderId; }
    Long getBrandId() { return brandId; }
    Long getCustomerId() { return customerId; }
    long getExpectedPoints() { return expectedPoints; }
    String getSignature() { return signature; }
}

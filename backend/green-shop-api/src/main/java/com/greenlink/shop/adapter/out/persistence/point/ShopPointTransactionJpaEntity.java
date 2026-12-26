package com.greenlink.shop.adapter.out.persistence.point;

import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.model.PointTransactionType;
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

/** 포인트 거래 내역. 같은 주문의 같은 유형(적립 등)은 한 번만((order_id, type) 유니크, order_id null 은 중복 허용). */
@Entity
@Table(name = "shop_point_transactions",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_shop_point_tx_order_type", columnNames = {"order_id", "type"}),
        @UniqueConstraint(name = "uk_shop_point_tx_dedup", columnNames = "dedup_key")},
    indexes = {
        @Index(name = "idx_shop_point_tx_brand_customer", columnList = "brand_id, customer_id, id"),
        @Index(name = "idx_shop_point_tx_ref_order", columnList = "ref_order_id")})
public class ShopPointTransactionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PointTransactionType type;

    @Column(nullable = false)
    private long amount;

    @Column(name = "balance_after", nullable = false)
    private long balanceAfter;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "order_no", length = 30)
    private String orderNo;

    @Column(length = 200)
    private String reason;

    @Column(name = "admin_id")
    private Long adminId;

    @Column(name = "admin_name", length = 50)
    private String adminName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** 판매주문 적립·취소·조정(#1207)의 주문 — 한 주문에 여러 줄이라 order_id(유일) 대신 */
    @Column(name = "ref_order_id")
    private Long refOrderId;

    /** 같은 변화를 두 번 쌓지 않게(ORDER:{주문}:{순번}) */
    @Column(name = "dedup_key", length = 60)
    private String dedupKey;

    protected ShopPointTransactionJpaEntity() {}

    static ShopPointTransactionJpaEntity from(PointTransaction t) {
        ShopPointTransactionJpaEntity e = new ShopPointTransactionJpaEntity();
        e.brandId = t.brandId();
        e.customerId = t.customerId();
        e.type = t.type();
        e.amount = t.amount();
        e.balanceAfter = t.balanceAfter();
        e.orderId = t.orderId();
        e.orderNo = t.orderNo();
        e.reason = t.reason();
        e.adminId = t.adminId();
        e.adminName = t.adminName();
        e.createdAt = t.createdAt();
        e.refOrderId = t.refOrderId();
        e.dedupKey = t.dedupKey();
        return e;
    }

    PointTransaction toDomain() {
        return new PointTransaction(id, brandId, customerId, type, amount, balanceAfter, orderId, orderNo, reason, adminId,
            adminName, createdAt, refOrderId, dedupKey);
    }
}

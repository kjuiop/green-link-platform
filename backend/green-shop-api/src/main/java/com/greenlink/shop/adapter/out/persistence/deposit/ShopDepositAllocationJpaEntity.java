package com.greenlink.shop.adapter.out.persistence.deposit;

import com.greenlink.shopcore.domain.deposit.model.DepositAllocation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** 입금 배분(#1113). 해제는 released_at 만 남긴다 — 지우지 않는다 */
@Entity
@Table(name = "shop_deposit_allocations", indexes = {
    @Index(name = "idx_shop_deposit_alloc_order", columnList = "order_id"),
    @Index(name = "idx_shop_deposit_alloc_deposit", columnList = "deposit_id")})
public class ShopDepositAllocationJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deposit_id", nullable = false)
    private ShopDepositJpaEntity deposit;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private long amount;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    protected ShopDepositAllocationJpaEntity() {}

    static ShopDepositAllocationJpaEntity of(ShopDepositJpaEntity deposit, DepositAllocation a) {
        ShopDepositAllocationJpaEntity j = new ShopDepositAllocationJpaEntity();
        j.deposit = deposit;
        j.orderId = a.orderId();
        j.amount = a.amount();
        j.createdAt = a.createdAt();
        j.releasedAt = a.releasedAt();
        return j;
    }

    void release(LocalDateTime at) {
        if (releasedAt == null && at != null) {
            releasedAt = at;
        }
    }

    DepositAllocation toDomain() {
        return new DepositAllocation(id, deposit.getId(), orderId, amount, createdAt, releasedAt);
    }

    Long getId() { return id; }
    ShopDepositJpaEntity getDeposit() { return deposit; }
    Long getOrderId() { return orderId; }
    long getAmount() { return amount; }
    LocalDateTime getCreatedAt() { return createdAt; }
    LocalDateTime getReleasedAt() { return releasedAt; }
}

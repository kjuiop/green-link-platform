package com.greenlink.shop.adapter.out.persistence.ledger;

import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.LedgerKind;
import com.greenlink.shopcore.domain.ledger.model.LedgerReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** 장부 줄(#1111). 쌓기만 한다 — 수정·삭제 없음 */
@Entity
@Table(name = "shop_ledger_entries", indexes = {
    @Index(name = "idx_shop_ledger_brand_occurred", columnList = "brand_id, occurred_at"),
    @Index(name = "idx_shop_ledger_order", columnList = "order_id, kind")})
public class ShopLedgerEntryJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "customer_id")
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LedgerKind kind;

    @Column(nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LedgerReason reason;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    protected ShopLedgerEntryJpaEntity() {}

    LedgerEntry toDomain() {
        return new LedgerEntry(id, brandId, companyId, orderId, customerId, kind, amount, reason, occurredAt);
    }

    static ShopLedgerEntryJpaEntity from(LedgerEntry e) {
        ShopLedgerEntryJpaEntity j = new ShopLedgerEntryJpaEntity();
        j.brandId = e.brandId();
        j.companyId = e.companyId();
        j.orderId = e.orderId();
        j.customerId = e.customerId();
        j.kind = e.kind();
        j.amount = e.amount();
        j.reason = e.reason();
        j.occurredAt = e.occurredAt();
        return j;
    }
}

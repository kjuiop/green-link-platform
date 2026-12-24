package com.greenlink.shop.adapter.out.persistence.deposit;

import com.greenlink.shopcore.domain.deposit.model.DepositMethod;
import com.greenlink.shopcore.domain.deposit.model.DepositRefund;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 입금 환불 기록(#1119). 취소는 cancelled_at 만 남긴다 — 지우지 않는다 */
@Entity
@Table(name = "shop_deposit_refunds", indexes = @Index(name = "idx_shop_deposit_refund_deposit", columnList = "deposit_id"))
public class ShopDepositRefundJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deposit_id", nullable = false)
    private ShopDepositJpaEntity deposit;

    @Column(name = "refunded_on", nullable = false)
    private LocalDate refundedOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DepositMethod method;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 200)
    private String reason;

    @Column(name = "created_by_name", length = 50)
    private String createdByName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    protected ShopDepositRefundJpaEntity() {}

    static ShopDepositRefundJpaEntity of(ShopDepositJpaEntity deposit, DepositRefund r) {
        ShopDepositRefundJpaEntity j = new ShopDepositRefundJpaEntity();
        j.deposit = deposit;
        j.refundedOn = r.refundedOn();
        j.method = r.method();
        j.amount = r.amount();
        j.reason = r.reason();
        j.createdByName = r.createdByName();
        j.createdAt = r.createdAt();
        j.cancelledAt = r.cancelledAt();
        j.cancelReason = r.cancelReason();
        return j;
    }

    void cancel(LocalDateTime at, String reason) {
        if (cancelledAt == null && at != null) {
            cancelledAt = at;
            cancelReason = reason;
        }
    }

    DepositRefund toDomain() {
        return new DepositRefund(id, deposit.getId(), refundedOn, method, amount, reason, createdByName, createdAt,
            cancelledAt, cancelReason);
    }

    Long getId() { return id; }
}

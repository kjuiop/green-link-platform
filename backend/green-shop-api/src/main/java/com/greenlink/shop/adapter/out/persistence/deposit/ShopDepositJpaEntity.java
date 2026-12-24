package com.greenlink.shop.adapter.out.persistence.deposit;

import com.greenlink.shopcore.domain.deposit.model.DepositMethod;
import com.greenlink.shopcore.domain.deposit.model.DepositStatus;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 입금(#1113). 취소는 status 만 바꾼다 — 지우지 않는다 */
@Entity
@Table(name = "shop_deposits", indexes = {
    @Index(name = "idx_shop_deposits_brand_received", columnList = "brand_id, received_on"),
    @Index(name = "idx_shop_deposits_brand_customer", columnList = "brand_id, customer_id")})
public class ShopDepositJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "received_on", nullable = false)
    private LocalDate receivedOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DepositMethod method;

    @Column(nullable = false)
    private long amount;

    @Column(name = "depositor_name", length = 50)
    private String depositorName;

    @Column(length = 500)
    private String memo;

    @Column(name = "created_by_admin_id")
    private Long createdByAdminId;

    @Column(name = "created_by_name", length = 50)
    private String createdByName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DepositStatus status;

    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "deposit", cascade = CascadeType.ALL)
    @OrderBy("id asc")
    @BatchSize(size = 100)
    private List<ShopDepositAllocationJpaEntity> allocations = new ArrayList<>();

    @OneToMany(mappedBy = "deposit", cascade = CascadeType.ALL)
    @OrderBy("id asc")
    @BatchSize(size = 100)
    private List<ShopDepositRefundJpaEntity> refunds = new ArrayList<>();

    protected ShopDepositJpaEntity() {}

    static ShopDepositJpaEntity from(ShopDeposit d) {
        ShopDepositJpaEntity j = new ShopDepositJpaEntity();
        j.brandId = d.getBrandId();
        j.companyId = d.getCompanyId();
        j.customerId = d.getCustomerId();
        j.receivedOn = d.getReceivedOn();
        j.method = d.getMethod();
        j.amount = d.getAmount();
        j.depositorName = d.getDepositorName();
        j.memo = d.getMemo();
        j.createdByAdminId = d.getCreatedByAdminId();
        j.createdByName = d.getCreatedByName();
        j.createdAt = d.getCreatedAt();
        j.apply(d);
        return j;
    }

    /**
     * 바뀔 수 있는 것만 반영: 상태·취소 정보, 고객(미지정 → 지정, #1119), 새 배분·환불(id 없음) 추가,
     * 기존 배분의 해제 시각, 기존 환불의 취소 정보.
     * 금액·입금일 등은 등록 뒤 바꾸지 않는다(틀리면 취소 후 다시 등록).
     */
    void apply(ShopDeposit d) {
        status = d.getStatus();
        if (customerId == null) {
            customerId = d.getCustomerId();
        }
        cancelReason = d.getCancelReason();
        cancelledAt = d.getCancelledAt();
        for (var a : d.getAllocations()) {
            if (a.id() == null) {
                allocations.add(ShopDepositAllocationJpaEntity.of(this, a));
            } else {
                allocations.stream().filter(e -> a.id().equals(e.getId())).findFirst()
                    .ifPresent(e -> e.release(a.releasedAt()));
            }
        }
        for (var r : d.getRefunds()) {
            if (r.id() == null) {
                refunds.add(ShopDepositRefundJpaEntity.of(this, r));
            } else {
                refunds.stream().filter(e -> r.id().equals(e.getId())).findFirst()
                    .ifPresent(e -> e.cancel(r.cancelledAt(), r.cancelReason()));
            }
        }
    }

    ShopDeposit toDomain() {
        return ShopDeposit.restore(id, brandId, companyId, customerId, receivedOn, method, amount, depositorName, memo,
            createdByAdminId, createdByName, status, cancelReason, cancelledAt, createdAt,
            allocations.stream().map(ShopDepositAllocationJpaEntity::toDomain).toList(),
            refunds.stream().map(ShopDepositRefundJpaEntity::toDomain).toList());
    }

    Long getId() { return id; }
    LocalDate getReceivedOn() { return receivedOn; }
    DepositMethod getMethod() { return method; }
    String getDepositorName() { return depositorName; }
    DepositStatus getStatus() { return status; }
}

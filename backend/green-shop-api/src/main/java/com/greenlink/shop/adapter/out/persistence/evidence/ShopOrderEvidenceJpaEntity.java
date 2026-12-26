package com.greenlink.shop.adapter.out.persistence.evidence;

import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;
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
import jakarta.persistence.Version;

import java.time.LocalDateTime;

/** 주문 증빙처리 상태(#1200) — 주문당 1행(유일 제약). 행이 없으면 미처리 */
@Entity
@Table(name = "shop_order_evidence",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_order_evidence_order", columnNames = "order_id"),
    indexes = @Index(name = "idx_shop_order_evidence_brand_status", columnList = "brand_id, status"))
public class ShopOrderEvidenceJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EvidenceStatus status;

    @Column(name = "changed_by_admin_id")
    private Long changedByAdminId;

    @Column(name = "changed_by_name", length = 50)
    private String changedByName;

    @Column(name = "changed_at")
    private LocalDateTime changedAt;

    @Column(length = 100)
    private String reason;

    protected ShopOrderEvidenceJpaEntity() {}

    static ShopOrderEvidenceJpaEntity from(OrderEvidence e) {
        ShopOrderEvidenceJpaEntity j = new ShopOrderEvidenceJpaEntity();
        j.brandId = e.getBrandId();
        j.orderId = e.getOrderId();
        j.apply(e);
        return j;
    }

    void apply(OrderEvidence e) {
        status = e.getStatus();
        changedByAdminId = e.getChangedByAdminId();
        changedByName = e.getChangedByName();
        changedAt = e.getChangedAt();
        reason = e.getReason();
    }

    OrderEvidence toDomain() {
        return OrderEvidence.restore(id, version, brandId, orderId, status, changedByAdminId, changedByName, changedAt,
            reason);
    }

    Long getVersion() { return version; }
    public Long getOrderId() { return orderId; }
    public EvidenceStatus getStatus() { return status; }
}

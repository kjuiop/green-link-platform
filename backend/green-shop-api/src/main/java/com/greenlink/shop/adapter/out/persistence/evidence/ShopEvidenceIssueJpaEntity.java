package com.greenlink.shop.adapter.out.persistence.evidence;

import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.model.EvidenceSource;
import com.greenlink.shopcore.domain.evidence.model.EvidenceType;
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

/** 증빙 발행 기록(#1200) — 한 주문 여러 건, 지우지 않는다(되돌림 표시) */
@Entity
@Table(name = "shop_order_evidence_issues",
    indexes = @Index(name = "idx_shop_evidence_issue_order", columnList = "brand_id, order_id"))
public class ShopEvidenceIssueJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EvidenceType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EvidenceSource source;

    @Column(name = "internal_doc_id", length = 50)
    private String internalDocId;

    @Column(name = "external_no", length = 100)
    private String externalNo;

    @Column(length = 200)
    private String memo;

    @Column(length = 200)
    private String result;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "issued_by_admin_id")
    private Long issuedByAdminId;

    @Column(name = "issued_by_name", length = 50)
    private String issuedByName;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_by_name", length = 50)
    private String revokedByName;

    @Column(name = "revoke_reason", length = 100)
    private String revokeReason;

    protected ShopEvidenceIssueJpaEntity() {}

    static ShopEvidenceIssueJpaEntity from(EvidenceIssue i) {
        ShopEvidenceIssueJpaEntity e = new ShopEvidenceIssueJpaEntity();
        e.brandId = i.getBrandId();
        e.orderId = i.getOrderId();
        e.type = i.getType();
        e.source = i.getSource();
        e.internalDocId = i.getInternalDocId();
        e.externalNo = i.getExternalNo();
        e.memo = i.getMemo();
        e.result = i.getResult();
        e.issuedAt = i.getIssuedAt();
        e.issuedByAdminId = i.getIssuedByAdminId();
        e.issuedByName = i.getIssuedByName();
        e.apply(i);
        return e;
    }

    /** 바뀌는 것은 되돌림 표시뿐 */
    void apply(EvidenceIssue i) {
        revokedAt = i.getRevokedAt();
        revokedByName = i.getRevokedByName();
        revokeReason = i.getRevokeReason();
    }

    EvidenceIssue toDomain() {
        return EvidenceIssue.restore(id, brandId, orderId, type, source, internalDocId, externalNo, memo, result, issuedAt,
            issuedByAdminId, issuedByName, revokedAt, revokedByName, revokeReason);
    }
}

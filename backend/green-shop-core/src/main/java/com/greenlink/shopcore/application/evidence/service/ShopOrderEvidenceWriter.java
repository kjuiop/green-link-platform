package com.greenlink.shopcore.application.evidence.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.EvidenceType;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;
import com.greenlink.shopcore.domain.evidence.port.EvidenceIssueRepository;
import com.greenlink.shopcore.domain.evidence.port.OrderEvidenceRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/** 증빙 상태·발행 기록·감사 로그(주문 이력)를 한 트랜잭션으로(#1200). 서비스와 다른 빈 — 자기 호출 금지(#1053). */
@Component
public class ShopOrderEvidenceWriter {

    static final Map<EvidenceType, String> TYPE_LABEL = Map.of(
        EvidenceType.TAX_INVOICE, "세금계산서",
        EvidenceType.CASH_RECEIPT, "현금영수증",
        EvidenceType.TRANSACTION_STATEMENT, "거래명세표",
        EvidenceType.SIMPLE_RECEIPT, "간이영수증",
        EvidenceType.OTHER, "기타");

    private final OrderEvidenceRepository evidenceRepository;
    private final EvidenceIssueRepository issueRepository;
    private final AuditRecorder audit;

    public ShopOrderEvidenceWriter(OrderEvidenceRepository evidenceRepository, EvidenceIssueRepository issueRepository,
                                   AuditRecorder audit) {
        this.evidenceRepository = evidenceRepository;
        this.issueRepository = issueRepository;
        this.audit = audit;
    }

    @Transactional
    public OrderEvidence markIssued(Long brandId, ShopOrder order, EvidenceType type, String externalNo, String memo,
                                    Long adminId, String adminName, LocalDateTime now) {
        OrderEvidence evidence = current(brandId, order);
        EvidenceIssue issue = EvidenceIssue.manual(brandId, order.getId(), type, externalNo, memo, adminId, adminName, now);
        evidence.markIssued(adminId, adminName, now);
        OrderEvidence saved = evidenceRepository.save(evidence);
        issueRepository.save(issue);
        record(brandId, order, "발행완료 · " + TYPE_LABEL.get(type)
            + (issue.getExternalNo() == null ? "" : " · " + issue.getExternalNo()));
        return saved;
    }

    @Transactional
    public OrderEvidence markNotRequired(Long brandId, ShopOrder order, String reason, Long adminId, String adminName,
                                         LocalDateTime now) {
        OrderEvidence evidence = current(brandId, order);
        evidence.markNotRequired(adminId, adminName, now, reason);
        OrderEvidence saved = evidenceRepository.save(evidence);
        record(brandId, order, "발행 불필요" + (saved.getReason() == null ? "" : " · " + saved.getReason()));
        return saved;
    }

    @Transactional
    public OrderEvidence revert(Long brandId, ShopOrder order, String reason, Long adminId, String adminName,
                                LocalDateTime now) {
        OrderEvidence evidence = current(brandId, order);
        EvidenceStatus before = evidence.getStatus();
        evidence.revert(adminId, adminName, now, reason);
        OrderEvidence saved = evidenceRepository.save(evidence);
        if (before == EvidenceStatus.ISSUED) {
            // 발행 기록은 지우지 않고 되돌림 표시(이력 보존)
            issueRepository.findAllByOrderId(brandId, order.getId()).stream().filter(EvidenceIssue::isActive)
                .forEach(i -> {
                    i.revoke(adminName, now, saved.getReason());
                    issueRepository.save(i);
                });
        }
        record(brandId, order, "미처리로 되돌림(" + (before == EvidenceStatus.ISSUED ? "발행완료" : "발행 불필요") + ") · "
            + saved.getReason());
        return saved;
    }

    private OrderEvidence current(Long brandId, ShopOrder order) {
        return evidenceRepository.findByOrderId(brandId, order.getId())
            .orElse(OrderEvidence.pending(brandId, order.getId()));
    }

    private void record(Long brandId, ShopOrder order, String what) {
        audit.record(AuditEntry.of(AuditAction.ORDER_EVIDENCE, null, brandId, "ORDER", order.getId(),
            order.getOrderNo() + " 증빙 " + what));
    }
}

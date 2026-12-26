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
import java.util.List;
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

    /**
     * 월말 거래명세표 발행(#1201) — 명세표 저장과 같은 트랜잭션(호출하는 쪽 트랜잭션에 합류).
     * 이미 발행완료(세금계산서 등)면 상태는 그대로 두고 발행 기록만 더한다(한 주문 복수 증빙).
     */
    @Transactional
    public void issueByStatement(Long brandId, ShopOrder order, String statementNo, Long adminId, String adminName,
                                 LocalDateTime now) {
        OrderEvidence evidence = current(brandId, order);
        if (evidence.getStatus() != EvidenceStatus.ISSUED) {
            evidence.markIssued(adminId, adminName, now);
            evidenceRepository.save(evidence);
        }
        issueRepository.save(EvidenceIssue.statement(brandId, order.getId(), statementNo, adminId, adminName, now));
        record(brandId, order, "발행완료 · 거래명세표 · " + statementNo);
    }

    /**
     * 월말 거래명세표 취소(#1201) — 그 명세표 발행 기록만 되돌림 표시. 다른 유효 기록(세금계산서 등)이 없으면 미처리로.
     */
    @Transactional
    public void revokeStatement(Long brandId, ShopOrder order, String statementNo, String reason, Long adminId,
                                String adminName, LocalDateTime now) {
        List<EvidenceIssue> issues = issueRepository.findAllByOrderId(brandId, order.getId());
        issues.stream().filter(i -> i.isActiveStatement(statementNo)).forEach(i -> {
            i.revoke(adminName, now, reason);
            issueRepository.save(i);
        });
        boolean othersActive = issues.stream().anyMatch(EvidenceIssue::isActive);
        OrderEvidence evidence = current(brandId, order);
        boolean reverted = !othersActive && evidence.getStatus() == EvidenceStatus.ISSUED;
        if (reverted) {
            evidence.revert(adminId, adminName, now, reason);
            evidenceRepository.save(evidence);
        }
        record(brandId, order, "거래명세표 " + statementNo + " 취소" + (reverted ? "(미처리로)" : "") + " · " + reason);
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

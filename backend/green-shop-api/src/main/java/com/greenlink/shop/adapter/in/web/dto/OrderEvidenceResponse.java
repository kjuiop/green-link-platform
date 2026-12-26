package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase.EvidenceView;
import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;

import java.time.LocalDateTime;
import java.util.List;

/** 주문 증빙처리(#1200) 상세 영역. issues 는 최근 것부터, revoked 면 되돌린 기록. statementNo: 든 월말 거래명세표(#1201) */
public record OrderEvidenceResponse(String status, String changedByName, LocalDateTime changedAt, String reason,
                                    List<Issue> issues, boolean canRevert, boolean cancelled,
                                    String statementNo) {

    public record Issue(Long id, String type, String source, String externalNo, String memo, String internalDocId,
                        LocalDateTime issuedAt, String issuedByName, boolean revoked, LocalDateTime revokedAt,
                        String revokedByName, String revokeReason) {
        static Issue from(EvidenceIssue i) {
            return new Issue(i.getId(), i.getType().name(), i.getSource().name(), i.getExternalNo(), i.getMemo(),
                i.getInternalDocId(), i.getIssuedAt(), i.getIssuedByName(), !i.isActive(), i.getRevokedAt(),
                i.getRevokedByName(), i.getRevokeReason());
        }
    }

    public static OrderEvidenceResponse from(EvidenceView v) {
        OrderEvidence e = v.evidence();
        return new OrderEvidenceResponse(e.getStatus().name(), e.getChangedByName(), e.getChangedAt(), e.getReason(),
            v.issues().stream().map(Issue::from).toList(), v.canRevert(), v.cancelled(), v.statementNo());
    }
}

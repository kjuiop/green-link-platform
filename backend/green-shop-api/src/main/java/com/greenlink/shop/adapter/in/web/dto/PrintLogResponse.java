package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.print.model.PrintLog;

import java.time.LocalDateTime;

public record PrintLogResponse(Long id, Long orderId, String docType, String templateVersion, Long requestedByAdminId,
                               String requestedByName, LocalDateTime requestedAt, String status,
                               LocalDateTime resolvedAt, String reprintReason, boolean showAmount, String ribbonLeft,
                               String ribbonRight, String cardMessage, boolean appliedToOrder,
                               boolean canResolve) {

    /** canResolve: 요청 상태이고 보는 사람이 요청자·슈퍼관리자 — 화면이 [인쇄됨]/[안 됨]을 보여 줄지 */
    public static PrintLogResponse from(PrintLog p, Long viewerAdminId, boolean viewerSuper) {
        return new PrintLogResponse(p.getId(), p.getOrderId(), p.getDocType().name(), p.getTemplateVersion(),
            p.getRequestedByAdminId(), p.getRequestedByName(), p.getRequestedAt(), p.getStatus().name(),
            p.getResolvedAt(), p.getReprintReason(), p.isShowAmount(), p.getRibbonLeft(), p.getRibbonRight(),
            p.getCardMessage(), p.isAppliedToOrder(),
            p.getStatus() == com.greenlink.shopcore.domain.print.model.PrintStatus.REQUESTED
                && (viewerSuper || java.util.Objects.equals(p.getRequestedByAdminId(), viewerAdminId)));
    }
}

package com.greenlink.shopcore.domain.print.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 주문 문서 출력 기록(#1125, 명세 8.3). 인쇄한 문구는 스냅샷으로 남긴다 — 원본 주문과 다를 수 있다(T-027).
 * 상태는 REQUESTED → PRINTED / CANCELLED 한 번만 바뀐다.
 */
public class PrintLog {

    public static final int REASON_MAX = 100;

    private Long id;
    private Long brandId;
    private Long orderId;
    private PrintDocType docType;
    private String templateVersion;
    private Long requestedByAdminId;
    private String requestedByName;
    private LocalDateTime requestedAt;
    private PrintStatus status;
    private LocalDateTime resolvedAt;
    private String reprintReason;
    private boolean showAmount;
    private String ribbonLeft;
    private String ribbonRight;
    private String cardMessage;
    private boolean appliedToOrder;

    private PrintLog() {}

    public static PrintLog request(Long brandId, Long orderId, PrintDocType docType, Long adminId, String adminName,
                                   LocalDateTime now, String reprintReason, boolean showAmount, String ribbonLeft,
                                   String ribbonRight, String cardMessage, boolean appliedToOrder) {
        PrintLog p = new PrintLog();
        p.brandId = brandId;
        p.orderId = orderId;
        p.docType = Objects.requireNonNull(docType);
        p.templateVersion = docType.templateVersion();
        p.requestedByAdminId = adminId;
        p.requestedByName = adminName;
        p.requestedAt = now;
        p.status = PrintStatus.REQUESTED;
        p.reprintReason = normalizeReason(reprintReason);
        p.showAmount = showAmount;
        p.ribbonLeft = ribbonLeft;
        p.ribbonRight = ribbonRight;
        p.cardMessage = cardMessage;
        p.appliedToOrder = appliedToOrder;
        return p;
    }

    public static PrintLog restore(Long id, Long brandId, Long orderId, PrintDocType docType, String templateVersion,
                                   Long requestedByAdminId, String requestedByName, LocalDateTime requestedAt,
                                   PrintStatus status, LocalDateTime resolvedAt, String reprintReason, boolean showAmount,
                                   String ribbonLeft, String ribbonRight, String cardMessage, boolean appliedToOrder) {
        PrintLog p = new PrintLog();
        p.id = id;
        p.brandId = brandId;
        p.orderId = orderId;
        p.docType = docType;
        p.templateVersion = templateVersion;
        p.requestedByAdminId = requestedByAdminId;
        p.requestedByName = requestedByName;
        p.requestedAt = requestedAt;
        p.status = status;
        p.resolvedAt = resolvedAt;
        p.reprintReason = reprintReason;
        p.showAmount = showAmount;
        p.ribbonLeft = ribbonLeft;
        p.ribbonRight = ribbonRight;
        p.cardMessage = cardMessage;
        p.appliedToOrder = appliedToOrder;
        return p;
    }

    /** 사유 공백 정리. 100자 넘으면 PRINT_INVALID, 비면 null */
    public static String normalizeReason(String reason) {
        String v = reason == null ? "" : reason.trim();
        if (v.length() > REASON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.PRINT_INVALID);
        }
        return v.isEmpty() ? null : v;
    }

    /** 인쇄 결과 확인. 요청한 관리자 또는 슈퍼관리자만, 요청 상태에서만. */
    public void resolve(boolean printed, Long adminId, boolean superAdmin, LocalDateTime now) {
        if (status != PrintStatus.REQUESTED) {
            throw new ShopBusinessException(ShopErrorCode.PRINT_ALREADY_RESOLVED);
        }
        if (!superAdmin && !Objects.equals(requestedByAdminId, adminId)) {
            throw new ShopBusinessException(ShopErrorCode.PRINT_NOT_REQUESTER);
        }
        status = printed ? PrintStatus.PRINTED : PrintStatus.CANCELLED;
        resolvedAt = now;
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public Long getOrderId() { return orderId; }
    public PrintDocType getDocType() { return docType; }
    public String getTemplateVersion() { return templateVersion; }
    public Long getRequestedByAdminId() { return requestedByAdminId; }
    public String getRequestedByName() { return requestedByName; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public PrintStatus getStatus() { return status; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public String getReprintReason() { return reprintReason; }
    public boolean isShowAmount() { return showAmount; }
    public String getRibbonLeft() { return ribbonLeft; }
    public String getRibbonRight() { return ribbonRight; }
    public String getCardMessage() { return cardMessage; }
    public boolean isAppliedToOrder() { return appliedToOrder; }
}

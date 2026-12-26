package com.greenlink.shopcore.domain.evidence.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;

/**
 * 주문 증빙처리 상태(#1200) — 주문당 1개. 마지막으로 바꾼 사람·시각·사유를 함께 둔다(바뀐 흐름은 감사 로그·발행 기록에 남는다).
 * <pre>
 * PENDING ─발행완료→ ISSUED ─되돌리기→ PENDING
 *    └─발행 불필요→ NOT_REQUIRED ─되돌리기→ PENDING
 * </pre>
 * 발행 불필요에서 바로 발행완료로 바꾸는 것도 허용(나중에 고객이 증빙을 요청한 경우).
 */
public class OrderEvidence {

    public static final int REASON_MAX = 100;

    private Long id;
    private Long version;
    private Long brandId;
    private Long orderId;
    private EvidenceStatus status;
    private Long changedByAdminId;
    private String changedByName;
    private LocalDateTime changedAt;
    private String reason;

    private OrderEvidence() {}

    /** 아직 처리하지 않은 주문(저장 전) */
    public static OrderEvidence pending(Long brandId, Long orderId) {
        OrderEvidence e = new OrderEvidence();
        e.brandId = brandId;
        e.orderId = orderId;
        e.status = EvidenceStatus.PENDING;
        return e;
    }

    public static OrderEvidence restore(Long id, Long version, Long brandId, Long orderId, EvidenceStatus status,
                                        Long changedByAdminId, String changedByName, LocalDateTime changedAt,
                                        String reason) {
        OrderEvidence e = new OrderEvidence();
        e.id = id;
        e.version = version;
        e.brandId = brandId;
        e.orderId = orderId;
        e.status = status;
        e.changedByAdminId = changedByAdminId;
        e.changedByName = changedByName;
        e.changedAt = changedAt;
        e.reason = reason;
        return e;
    }

    /** 발행완료(수동 기록 또는 API 성공). 이미 발행완료면 거절 — 화면이 오래된 경우 */
    public void markIssued(Long adminId, String adminName, LocalDateTime now) {
        if (status == EvidenceStatus.ISSUED) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_STATE);
        }
        change(EvidenceStatus.ISSUED, adminId, adminName, now, null);
    }

    /** 발행 불필요 — 발행 기록이 아니다. 미처리에서만 */
    public void markNotRequired(Long adminId, String adminName, LocalDateTime now, String reason) {
        if (status != EvidenceStatus.PENDING) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_STATE);
        }
        change(EvidenceStatus.NOT_REQUIRED, adminId, adminName, now, normalize(reason, false));
    }

    /** 미처리로 되돌리기 — 사유 필수. 권한(대표·슈퍼)은 서비스에서 본다 */
    public void revert(Long adminId, String adminName, LocalDateTime now, String reason) {
        if (status == EvidenceStatus.PENDING) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_STATE);
        }
        change(EvidenceStatus.PENDING, adminId, adminName, now, normalize(reason, true));
    }

    private void change(EvidenceStatus next, Long adminId, String adminName, LocalDateTime now, String why) {
        status = next;
        changedByAdminId = adminId;
        changedByName = adminName;
        changedAt = now;
        reason = why;
    }

    public static String normalize(String reason, boolean required) {
        String v = reason == null ? "" : reason.trim();
        if (v.length() > REASON_MAX || (required && v.isEmpty())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_INVALID);
        }
        return v.isEmpty() ? null : v;
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public Long getBrandId() { return brandId; }
    public Long getOrderId() { return orderId; }
    public EvidenceStatus getStatus() { return status; }
    public Long getChangedByAdminId() { return changedByAdminId; }
    public String getChangedByName() { return changedByName; }
    public LocalDateTime getChangedAt() { return changedAt; }
    public String getReason() { return reason; }
}

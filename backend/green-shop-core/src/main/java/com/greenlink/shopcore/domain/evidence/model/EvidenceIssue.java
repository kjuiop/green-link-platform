package com.greenlink.shopcore.domain.evidence.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;

/**
 * 증빙 발행 기록(#1200). 한 주문에 여러 건(다시 발행·종류별). 지우지 않고, 미처리로 되돌리면 되돌림 표시만 남긴다.
 * internalDocId: 샵 안 문서(월말 거래명세표 등, #1201) 연결, externalNo: 국세청 승인번호 등 외부 발행번호.
 * result: API 연동 결과(#1202) — 수동 기록은 null.
 */
public class EvidenceIssue {

    public static final int NUMBER_MAX = 100;
    public static final int MEMO_MAX = 200;

    private Long id;
    private Long brandId;
    private Long orderId;
    private EvidenceType type;
    private EvidenceSource source;
    private String internalDocId;
    private String externalNo;
    private String memo;
    private String result;
    private LocalDateTime issuedAt;
    private Long issuedByAdminId;
    private String issuedByName;
    private LocalDateTime revokedAt;
    private String revokedByName;
    private String revokeReason;

    private EvidenceIssue() {}

    /** 직원이 다른 곳(홈택스 등)에서 발행하고 기록 */
    public static EvidenceIssue manual(Long brandId, Long orderId, EvidenceType type, String externalNo, String memo,
                                       Long adminId, String adminName, LocalDateTime now) {
        if (type == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_INVALID);
        }
        EvidenceIssue i = new EvidenceIssue();
        i.brandId = brandId;
        i.orderId = orderId;
        i.type = type;
        i.source = EvidenceSource.MANUAL;
        i.externalNo = text(externalNo, NUMBER_MAX);
        i.memo = text(memo, MEMO_MAX);
        i.issuedAt = now;
        i.issuedByAdminId = adminId;
        i.issuedByName = adminName;
        return i;
    }

    /** 월말 거래명세표(#1201)로 발행 — internalDocId = 명세표 번호 */
    public static EvidenceIssue statement(Long brandId, Long orderId, String statementNo, Long adminId, String adminName,
                                          LocalDateTime now) {
        EvidenceIssue i = new EvidenceIssue();
        i.brandId = brandId;
        i.orderId = orderId;
        i.type = EvidenceType.TRANSACTION_STATEMENT;
        i.source = EvidenceSource.MANUAL;
        i.internalDocId = statementNo;
        i.memo = "월말 거래명세표";
        i.issuedAt = now;
        i.issuedByAdminId = adminId;
        i.issuedByName = adminName;
        return i;
    }

    /** 이 명세표로 만든 유효한 기록인지 */
    public boolean isActiveStatement(String statementNo) {
        return isActive() && type == EvidenceType.TRANSACTION_STATEMENT && statementNo.equals(internalDocId);
    }

    public static EvidenceIssue restore(Long id, Long brandId, Long orderId, EvidenceType type, EvidenceSource source,
                                        String internalDocId, String externalNo, String memo, String result,
                                        LocalDateTime issuedAt, Long issuedByAdminId, String issuedByName,
                                        LocalDateTime revokedAt, String revokedByName, String revokeReason) {
        EvidenceIssue i = new EvidenceIssue();
        i.id = id;
        i.brandId = brandId;
        i.orderId = orderId;
        i.type = type;
        i.source = source;
        i.internalDocId = internalDocId;
        i.externalNo = externalNo;
        i.memo = memo;
        i.result = result;
        i.issuedAt = issuedAt;
        i.issuedByAdminId = issuedByAdminId;
        i.issuedByName = issuedByName;
        i.revokedAt = revokedAt;
        i.revokedByName = revokedByName;
        i.revokeReason = revokeReason;
        return i;
    }

    /** 미처리로 되돌릴 때 — 기록은 남기고 되돌림 표시 */
    public void revoke(String adminName, LocalDateTime now, String reason) {
        if (revokedAt != null) {
            return;
        }
        revokedAt = now;
        revokedByName = adminName;
        revokeReason = reason;
    }

    public boolean isActive() { return revokedAt == null; }

    private static String text(String v, int max) {
        String t = v == null ? "" : v.trim();
        if (t.length() > max) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_EVIDENCE_INVALID);
        }
        return t.isEmpty() ? null : t;
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public Long getOrderId() { return orderId; }
    public EvidenceType getType() { return type; }
    public EvidenceSource getSource() { return source; }
    public String getInternalDocId() { return internalDocId; }
    public String getExternalNo() { return externalNo; }
    public String getMemo() { return memo; }
    public String getResult() { return result; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public Long getIssuedByAdminId() { return issuedByAdminId; }
    public String getIssuedByName() { return issuedByName; }
    public LocalDateTime getRevokedAt() { return revokedAt; }
    public String getRevokedByName() { return revokedByName; }
    public String getRevokeReason() { return revokeReason; }
}

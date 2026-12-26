package com.greenlink.shopcore.domain.statement.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * 월말 거래명세표(#1201) — 고객·월 단위로 여러 주문을 묶어 발행완료 처리한 기록.
 * 금액은 발행 당시 스냅샷. 고친 금액은 명세표를 취소하고 다시 발행한다(발행한 문서는 바꾸지 않는다).
 * 고객 전달상태는 발행과 별개.
 */
public class ShopStatement {

    public static final int NUMBER_MAX = 100;
    public static final int MEMO_MAX = 200;
    public static final int REASON_MAX = 100;

    private Long id;
    private Long brandId;
    private Long customerId;
    private YearMonth month;
    private String statementNo;
    private int orderCount;
    private long totalAmount;
    private StatementStatus status;
    private String externalNo;
    private String memo;
    private LocalDateTime issuedAt;
    private Long issuedByAdminId;
    private String issuedByName;
    private LocalDateTime deliveredAt;
    private String deliveredByName;
    private LocalDateTime voidedAt;
    private String voidedByName;
    private String voidReason;

    private ShopStatement() {}

    public static ShopStatement issue(Long brandId, Long customerId, YearMonth month, String statementNo,
                                      int orderCount, long totalAmount, String externalNo, String memo,
                                      Long adminId, String adminName, LocalDateTime now) {
        if (orderCount <= 0) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_INVALID);
        }
        ShopStatement s = new ShopStatement();
        s.brandId = brandId;
        s.customerId = customerId;
        s.month = month;
        s.statementNo = statementNo;
        s.orderCount = orderCount;
        s.totalAmount = totalAmount;
        s.status = StatementStatus.ISSUED;
        s.externalNo = text(externalNo, NUMBER_MAX, false);
        s.memo = text(memo, MEMO_MAX, false);
        s.issuedAt = now;
        s.issuedByAdminId = adminId;
        s.issuedByName = adminName;
        return s;
    }

    public static ShopStatement restore(Long id, Long brandId, Long customerId, YearMonth month, String statementNo,
                                        int orderCount, long totalAmount, StatementStatus status, String externalNo,
                                        String memo, LocalDateTime issuedAt, Long issuedByAdminId, String issuedByName,
                                        LocalDateTime deliveredAt, String deliveredByName, LocalDateTime voidedAt,
                                        String voidedByName, String voidReason) {
        ShopStatement s = new ShopStatement();
        s.id = id;
        s.brandId = brandId;
        s.customerId = customerId;
        s.month = month;
        s.statementNo = statementNo;
        s.orderCount = orderCount;
        s.totalAmount = totalAmount;
        s.status = status;
        s.externalNo = externalNo;
        s.memo = memo;
        s.issuedAt = issuedAt;
        s.issuedByAdminId = issuedByAdminId;
        s.issuedByName = issuedByName;
        s.deliveredAt = deliveredAt;
        s.deliveredByName = deliveredByName;
        s.voidedAt = voidedAt;
        s.voidedByName = voidedByName;
        s.voidReason = voidReason;
        return s;
    }

    /** 명세표 취소 — 사유 필수. 이미 취소면 거절(화면이 오래된 경우) */
    public void voidIt(String adminName, LocalDateTime now, String reason) {
        if (status == StatementStatus.VOIDED) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_STATE);
        }
        String why = text(reason, REASON_MAX, true);
        status = StatementStatus.VOIDED;
        voidedAt = now;
        voidedByName = adminName;
        voidReason = why;
    }

    /** 고객 전달 완료/취소 표시 — 발행과 별개. 취소된 명세표는 바꾸지 않는다 */
    public void markDelivered(boolean delivered, String adminName, LocalDateTime now) {
        if (status == StatementStatus.VOIDED) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_STATE);
        }
        deliveredAt = delivered ? now : null;
        deliveredByName = delivered ? adminName : null;
    }

    public boolean isIssued() { return status == StatementStatus.ISSUED; }

    private static String text(String v, int max, boolean required) {
        String t = v == null ? "" : v.trim();
        if (t.length() > max || (required && t.isEmpty())) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_INVALID);
        }
        return t.isEmpty() ? null : t;
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public Long getCustomerId() { return customerId; }
    public YearMonth getMonth() { return month; }
    public String getStatementNo() { return statementNo; }
    public int getOrderCount() { return orderCount; }
    public long getTotalAmount() { return totalAmount; }
    public StatementStatus getStatus() { return status; }
    public String getExternalNo() { return externalNo; }
    public String getMemo() { return memo; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public Long getIssuedByAdminId() { return issuedByAdminId; }
    public String getIssuedByName() { return issuedByName; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public String getDeliveredByName() { return deliveredByName; }
    public LocalDateTime getVoidedAt() { return voidedAt; }
    public String getVoidedByName() { return voidedByName; }
    public String getVoidReason() { return voidReason; }
}

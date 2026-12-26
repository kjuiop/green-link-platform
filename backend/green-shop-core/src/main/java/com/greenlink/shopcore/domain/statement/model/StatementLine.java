package com.greenlink.shopcore.domain.statement.model;

/**
 * 거래명세표에 든 주문(#1201). saleAmount 는 발행 당시 매출. active 인 동안 같은 주문은 다른 명세표에 넣을 수 없다
 * (저장소의 유일 제약으로도 막는다). 명세표를 취소하면 release.
 */
public class StatementLine {

    private Long id;
    private Long brandId;
    private Long statementId;
    private Long orderId;
    private String orderNo;
    private long saleAmount;
    private boolean active;

    private StatementLine() {}

    public static StatementLine of(Long brandId, Long statementId, Long orderId, String orderNo, long saleAmount) {
        StatementLine l = new StatementLine();
        l.brandId = brandId;
        l.statementId = statementId;
        l.orderId = orderId;
        l.orderNo = orderNo;
        l.saleAmount = saleAmount;
        l.active = true;
        return l;
    }

    public static StatementLine restore(Long id, Long brandId, Long statementId, Long orderId, String orderNo,
                                        long saleAmount, boolean active) {
        StatementLine l = of(brandId, statementId, orderId, orderNo, saleAmount);
        l.id = id;
        l.active = active;
        return l;
    }

    public void release() { active = false; }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public Long getStatementId() { return statementId; }
    public Long getOrderId() { return orderId; }
    public String getOrderNo() { return orderNo; }
    public long getSaleAmount() { return saleAmount; }
    public boolean isActive() { return active; }
}

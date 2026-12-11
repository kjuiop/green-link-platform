package com.greenlink.shopcore.application.deposit.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 고객 거래 장부 — 날짜순 매출(+)·입금(−)·환불(+)과 남은 잔액. balance 가 음수면 받을 돈보다 많이 받은 것.
 * prepaidBalance 는 이 고객 정상 입금의 미배분 합(선수금, #1119) — 과입금 주문의 배분은 해제 전까지 들어가지 않는다.
 * AI flower(PG) 주문은 빠진다.
 */
public record CustomerStatementView(Long customerId, String customerName, long saleTotal, long depositTotal,
                                    long refundTotal, long balance, long prepaidBalance, List<Line> lines) {

    /** REFUND: 환불(+, 받은 돈이 줄어 잔액이 다시 늘어난다, #1119) */
    public enum LineType { SALE, DEPOSIT, REFUND }

    /**
     * refId: SALE 이면 주문 id, DEPOSIT·REFUND 이면 입금 id.
     * label: SALE 이면 주문번호, DEPOSIT·REFUND 이면 수단(DepositMethod).
     * note: SALE 이면 장부 사유(LedgerReason), DEPOSIT 이면 입금자, REFUND 이면 환불 사유
     */
    public record Line(LocalDateTime at, LineType type, Long refId, String label, String note, long amount,
                       long balance) {}
}

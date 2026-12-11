package com.greenlink.shopcore.application.deposit.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 고객 거래 장부 — 날짜순 매출(+)·입금(−)과 남은 잔액. balance 가 음수면 받을 돈보다 많이 받은 것(선수금, 9c).
 * AI flower(PG) 주문은 빠진다.
 */
public record CustomerStatementView(Long customerId, String customerName, long saleTotal, long depositTotal,
                                    long balance, List<Line> lines) {

    public enum LineType { SALE, DEPOSIT }

    /**
     * refId: SALE 이면 주문 id, DEPOSIT 이면 입금 id.
     * label: SALE 이면 주문번호, DEPOSIT 이면 수단(DepositMethod). note: SALE 이면 장부 사유(LedgerReason), DEPOSIT 이면 입금자
     */
    public record Line(LocalDateTime at, LineType type, Long refId, String label, String note, long amount,
                       long balance) {}
}

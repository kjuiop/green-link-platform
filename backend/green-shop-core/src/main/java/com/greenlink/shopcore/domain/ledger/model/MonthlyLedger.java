package com.greenlink.shopcore.domain.ledger.model;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * 한 달 장부(#1111). sale·cost 는 그 달에 기록된 줄의 합(지난 달 주문의 이번 달 수정·취소 차액 포함).
 * depositTotal: 입금일이 이 달인 정상 입금 합(#1113, 매출월과 따로 — T-021).
 * costMissingCount: 이 달 행 중 원가 미등록(누적 매출 > 0, 누적 원가 0) 주문 수 — 있으면 이익은 확정 값이 아니다(T-020).
 */
public record MonthlyLedger(YearMonth month, long sale, long cost, long costMissingCount, long orderCount,
                            List<Row> rows, long depositTotal) {

    public long grossProfit() {
        return sale - cost;
    }

    public boolean profitConfirmed() {
        return costMissingCount == 0;
    }

    /** 주문별 행. monthSale·monthCost 는 이 달 기록 합, total 은 주문 누적 */
    public record Row(Long orderId, String orderNo, LocalDateTime createdAt, LocalDateTime deliveryAt,
                      String ordererName, String orderStatus, long monthSale, long monthCost,
                      OrderLedger.Totals total) {
    }
}

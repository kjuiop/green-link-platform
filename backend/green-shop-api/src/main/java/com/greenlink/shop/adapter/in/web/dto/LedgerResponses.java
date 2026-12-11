package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.ledger.model.MonthlyLedger;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;

import java.time.LocalDateTime;
import java.util.List;

/** 장부 응답(#1111) */
public final class LedgerResponses {

    private LedgerResponses() {}

    /** 주문 누적 매출·원가. costMissing: 매출은 있는데 원가 기록 없음(원가 0원 확정 아님) */
    public record Totals(long sale, long cost, long profit, boolean costMissing) {
        public static Totals from(OrderLedger.Totals t) {
            return new Totals(t.sale(), t.cost(), t.profit(), t.costMissing());
        }
    }

    public record Monthly(String month, long sale, long cost, long grossProfit, long costMissingCount,
                          boolean profitConfirmed, long orderCount, List<Row> rows, long depositTotal) {
        public static Monthly from(MonthlyLedger m) {
            return new Monthly(m.month().toString(), m.sale(), m.cost(), m.grossProfit(), m.costMissingCount(),
                m.profitConfirmed(), m.orderCount(), m.rows().stream().map(Row::from).toList(), m.depositTotal());
        }
    }

    public record Row(Long orderId, String orderNo, LocalDateTime createdAt, LocalDateTime deliveryAt,
                      String ordererName, String orderStatus, long monthSale, long monthCost, Totals total) {
        static Row from(MonthlyLedger.Row r) {
            return new Row(r.orderId(), r.orderNo(), r.createdAt(), r.deliveryAt(), r.ordererName(), r.orderStatus(),
                r.monthSale(), r.monthCost(), Totals.from(r.total()));
        }
    }
}

package com.greenlink.shopcore.domain.ledger.model;

import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 주문 하나가 장부에 "있어야 할" 매출·원가와, 지금까지 기록과의 차액 줄(#1111).
 * <ul>
 *   <li>매출: 결제 대기·기한 지남·고객 주문 취소는 0, 그 밖(직원 접수·결제 완료, 보류·완료 포함)은 판매 합계</li>
 *   <li>원가: 온우림에 발주돼 있고(ORDERED) 거절·취소가 아니면 온우림 발주 금액, 그 밖은 0. 수수료는 더하지 않는다(T-017)</li>
 * </ul>
 */
public final class OrderLedger {

    private OrderLedger() {}

    public static long expectedSale(ShopOrder o) {
        if (o.getStatus() == ShopOrderStatus.PAYMENT_PENDING || o.getStatus() == ShopOrderStatus.EXPIRED) {
            return 0;
        }
        if (o.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED) {
            return 0;
        }
        return o.getTotalAmount();
    }

    public static long expectedCost(ShopOrder o) {
        if (o.getStatus() != ShopOrderStatus.ORDERED) {
            return 0;
        }
        String p = o.getProgress().status();
        if (OnurimProgress.REJECTED.equals(p) || OnurimProgress.CANCELLED.equals(p)) {
            return 0;
        }
        return o.getOnurimCost();
    }

    /** 기록 합계(recorded)와 있어야 할 금액의 차이만 줄로. 차이가 없으면 빈 목록(같은 저장을 두 번 해도 한 번만) */
    public static List<LedgerEntry> diff(ShopOrder o, Totals recorded, LocalDateTime now) {
        List<LedgerEntry> out = new ArrayList<>(2);
        add(out, o, LedgerKind.SALE, recorded.sale(), expectedSale(o), now);
        add(out, o, LedgerKind.COST, recorded.cost(), expectedCost(o), now);
        return out;
    }

    private static void add(List<LedgerEntry> out, ShopOrder o, LedgerKind kind, long recorded, long expected,
                            LocalDateTime now) {
        long delta = expected - recorded;
        if (delta != 0) {
            out.add(new LedgerEntry(null, o.getBrandId(), o.getCompanyId(), o.getId(), o.getCustomerId(), kind, delta,
                LedgerReason.of(kind, recorded, expected), now));
        }
    }

    /** 주문의 장부 누적 합계 */
    public record Totals(long sale, long cost) {
        public static final Totals ZERO = new Totals(0, 0);

        public long profit() {
            return sale - cost;
        }

        /** 매출은 있는데 원가 기록이 없다 — 원가 0원 확정이 아니라 미등록(T-020) */
        public boolean costMissing() {
            return sale > 0 && cost == 0;
        }
    }
}

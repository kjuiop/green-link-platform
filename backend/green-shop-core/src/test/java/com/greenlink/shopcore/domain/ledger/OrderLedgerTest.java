package com.greenlink.shopcore.domain.ledger;

import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.LedgerKind;
import com.greenlink.shopcore.domain.ledger.model.LedgerReason;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 장부 매출·원가 규칙과 차액 기록(#1111, T-017~T-020) */
class OrderLedgerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 9, 0);

    private static ShopOrderDetails details() {
        return new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "서울 종로구 1", null,
            NOW.plusDays(1), null, null, "장례식장", "서울", "종로구", "FUNERAL", null);
    }

    private static BrandSaleSetting product(long onurimPrice) {
        return BrandSaleSetting.of(41L, 1L, 101L, 3L, 100000L, true, "가게", "근조화환 3단", null, 0, null,
            onurimPrice, true, false, true, true, NOW);
    }

    /** 직원 접수 주문: 판매 100,000원(1줄), 미발주 */
    private static ShopOrder staff(ShopCustomerOrderStatus orderStatus) {
        return ShopOrder.restore(5L, 0L, "S-20261211-AAA111", 1L, 7L, ShopOrderStatus.NOT_DISPATCHED, details(), 100000L,
                null, NOW.minusHours(1),
                List.of(ShopOrderItem.restore(31L, null, null, null, null, "근조 3단", "대", 1, 100000L, null, 100000L, 12L)))
            .withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "직원", null, null, null, null, null, 0, null, null),
                orderStatus, NOW, "직원");
    }

    private static ShopOrder dispatched(long onurimPrice) {
        ShopOrder o = staff(ShopCustomerOrderStatus.RECEIVED);
        o.markDispatched(o.getItems().stream().map(i -> i.dispatchAs(product(onurimPrice))).toList(), o.nextOnurimRef(),
            500L, "DF-500", "가게", NOW);
        return o;
    }

    /** AI flower 주문(결제 전): 판매 60,000원, 발주가 50,000원 */
    private static ShopOrder aiFlower() {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 60000L, true, "가게", "상품", null, 0, null,
            50000, true, false, true, true, NOW);
        ShopOrder placed = ShopOrder.place(1L, 7L, "S-20261211-BBB222", details(), List.of(ShopOrderItem.of(s, 1)),
            NOW.minusMinutes(5), 30);
        return ShopOrder.restore(6L, 0L, placed.getOrderNo(), 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            placed.getDetails(), placed.getTotalAmount(), placed.getExpiresAt(), placed.getCreatedAt(), placed.getItems());
    }

    private static OrderLedger.Totals sum(OrderLedger.Totals t, List<LedgerEntry> entries) {
        long sale = t.sale(), cost = t.cost();
        for (LedgerEntry e : entries) {
            if (e.kind() == LedgerKind.SALE) sale += e.amount(); else cost += e.amount();
        }
        return new OrderLedger.Totals(sale, cost);
    }

    @Test
    void 직원_접수_주문은_접수하자마자_매출_원가는_미등록() {
        ShopOrder o = staff(ShopCustomerOrderStatus.RECEIVED);

        List<LedgerEntry> entries = OrderLedger.diff(o, OrderLedger.Totals.ZERO, NOW);

        assertThat(entries).singleElement().satisfies(e -> {
            assertThat(e.kind()).isEqualTo(LedgerKind.SALE);
            assertThat(e.amount()).isEqualTo(100000);
            assertThat(e.reason()).isEqualTo(LedgerReason.RECOGNIZED);
            assertThat(e.brandId()).isEqualTo(1L);
            assertThat(e.companyId()).isEqualTo(7L);
            assertThat(e.orderId()).isEqualTo(5L);
            assertThat(e.occurredAt()).isEqualTo(NOW);
        });
        OrderLedger.Totals t = sum(OrderLedger.Totals.ZERO, entries);
        assertThat(t.costMissing()).isTrue();    // T-020 원가 0원 확정이 아니라 미등록
    }

    @Test
    void 같은_상태를_다시_맞추면_줄이_생기지_않는다() {
        ShopOrder o = dispatched(70000);
        OrderLedger.Totals t = sum(OrderLedger.Totals.ZERO, OrderLedger.diff(o, OrderLedger.Totals.ZERO, NOW));

        assertThat(OrderLedger.diff(o, t, NOW.plusMinutes(1))).isEmpty();
    }

    @Test
    void 보류_완료도_매출_유지_취소는_전액_차감() {
        assertThat(OrderLedger.expectedSale(staff(ShopCustomerOrderStatus.ON_HOLD))).isEqualTo(100000);
        assertThat(OrderLedger.expectedSale(staff(ShopCustomerOrderStatus.COMPLETED))).isEqualTo(100000);

        ShopOrder o = staff(ShopCustomerOrderStatus.RECEIVED);
        OrderLedger.Totals t = sum(OrderLedger.Totals.ZERO, OrderLedger.diff(o, OrderLedger.Totals.ZERO, NOW));
        o.changeStatus(ShopOrderStatusChange.CANCEL);

        assertThat(OrderLedger.diff(o, t, NOW.plusDays(20))).singleElement().satisfies(e -> {
            assertThat(e.kind()).isEqualTo(LedgerKind.SALE);
            assertThat(e.amount()).isEqualTo(-100000);
            assertThat(e.reason()).isEqualTo(LedgerReason.CANCELLED);
            assertThat(e.occurredAt()).isEqualTo(NOW.plusDays(20));   // 취소한 달에 차감 — 지난 달 줄은 그대로
        });
    }

    @Test
    void 발주하면_원가_1회_매출총이익은_판매가_빼기_발주가() {
        ShopOrder o = dispatched(70000);
        OrderLedger.Totals afterIntake = new OrderLedger.Totals(100000, 0);

        List<LedgerEntry> entries = OrderLedger.diff(o, afterIntake, NOW);

        assertThat(entries).singleElement().satisfies(e -> {
            assertThat(e.kind()).isEqualTo(LedgerKind.COST);
            assertThat(e.amount()).isEqualTo(70000);   // T-017 수수료 따로 더하지 않음
            assertThat(e.reason()).isEqualTo(LedgerReason.DISPATCHED);
        });
        OrderLedger.Totals t = sum(afterIntake, entries);
        assertThat(t.profit()).isEqualTo(30000);      // T-019
        assertThat(t.costMissing()).isFalse();
    }

    @Test
    void 온우림_거절_취소면_원가를_빼고_다른_수주사_재발주_금액으로_다시_잡는다() {
        ShopOrder o = dispatched(70000);
        OrderLedger.Totals t = new OrderLedger.Totals(100000, 70000);

        o.applyProgress(new OnurimProgress(OnurimProgress.REJECTED, null, null, NOW, "가게"));
        List<LedgerEntry> voided = OrderLedger.diff(o, t, NOW);
        assertThat(voided).singleElement().satisfies(e -> {
            assertThat(e.kind()).isEqualTo(LedgerKind.COST);
            assertThat(e.amount()).isEqualTo(-70000);    // T-018
            assertThat(e.reason()).isEqualTo(LedgerReason.DISPATCH_VOIDED);
        });
        t = sum(t, voided);

        assertThat(o.markReassigned(80000)).isTrue();
        o.applyProgress(new OnurimProgress(OnurimProgress.PENDING, null, null, NOW.plusMinutes(1), "새가게"));
        List<LedgerEntry> again = OrderLedger.diff(o, t, NOW.plusMinutes(1));
        assertThat(again).singleElement().satisfies(e -> assertThat(e.amount()).isEqualTo(80000));
        assertThat(sum(t, again).profit()).isEqualTo(20000);
    }

    @Test
    void 온우림_취소_후_다시_발주하면_새_발주가로_원가를_잡는다() {
        ShopOrder o = dispatched(70000);
        o.applyProgress(new OnurimProgress(OnurimProgress.CANCELLED, null, null, NOW, "가게"));
        assertThat(OrderLedger.expectedCost(o)).isZero();

        o.markDispatched(o.getItems().stream().map(i -> i.dispatchAs(product(65000))).toList(), o.nextOnurimRef(), 501L,
            "DF-501", "가게2", NOW);
        assertThat(OrderLedger.expectedCost(o)).isEqualTo(65000);
    }

    @Test
    void 수정으로_판매가가_바뀌면_차액만() {
        ShopOrder o = staff(ShopCustomerOrderStatus.RECEIVED);
        List<LedgerEntry> entries = OrderLedger.diff(o, new OrderLedger.Totals(120000, 0), NOW);
        assertThat(entries).singleElement().satisfies(e -> {
            assertThat(e.amount()).isEqualTo(-20000);
            assertThat(e.reason()).isEqualTo(LedgerReason.ADJUSTED);
        });
    }

    @Test
    void AI_flower_는_결제_전_매출_없음_결제하면_매출_발주하면_원가() {
        ShopOrder o = aiFlower();
        assertThat(OrderLedger.diff(o, OrderLedger.Totals.ZERO, NOW)).isEmpty();

        o.markPaid(NOW.minusMinutes(3));
        assertThat(OrderLedger.expectedSale(o)).isEqualTo(60000);
        assertThat(OrderLedger.expectedCost(o)).isZero();

        o.markOrdered(500L, "DF-500");
        assertThat(o.getOnurimAmount()).isEqualTo(50000);
        assertThat(OrderLedger.expectedCost(o)).isEqualTo(50000);
    }

    @Test
    void 결제_기한이_지난_주문은_매출이_없다() {
        ShopOrder o = aiFlower();
        o.expire(NOW.plusHours(1));
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.EXPIRED);
        assertThat(OrderLedger.diff(o, OrderLedger.Totals.ZERO, NOW)).isEmpty();
    }

    @Test
    void 기존_주문은_저장된_발주_금액이_없으면_줄_발주가_합으로() {
        ShopOrder o = ShopOrder.restore(5L, 0L, "S-1", 1L, 7L, ShopOrderStatus.ORDERED, details(), 100000L, null, NOW,
            List.of(ShopOrderItem.restore(31L, 41L, 101L, 3L, "가게", "근조", null, 2, 50000L, 35000L, 100000L, null)));
        assertThat(o.getOnurimAmount()).isNull();
        assertThat(OrderLedger.expectedCost(o)).isEqualTo(70000);
        assertThat(o.withOnurimAmount(60000L).getOnurimCost()).isEqualTo(60000);
    }

    @Test
    void 발주되지_않은_주문은_재발주_금액을_받지_않는다() {
        assertThat(staff(ShopCustomerOrderStatus.RECEIVED).markReassigned(80000)).isFalse();
    }
}

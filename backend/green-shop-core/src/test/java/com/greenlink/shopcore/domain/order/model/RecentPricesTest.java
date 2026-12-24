package com.greenlink.shopcore.domain.order.model;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

class RecentPricesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);

    private static ShopOrder order(long id, int daysAgo, ShopOrderStatus status, ShopCustomerOrderStatus orderStatus,
                                   ShopOrderItem... items) {
        ShopOrder o = Mockito.mock(ShopOrder.class, Mockito.withSettings().strictness(Strictness.LENIENT));
        given(o.getId()).willReturn(id);
        given(o.getOrderNo()).willReturn("S-" + id);
        given(o.getCreatedAt()).willReturn(NOW.minusDays(daysAgo));
        given(o.getStatus()).willReturn(status);
        given(o.getOrderStatus()).willReturn(orderStatus);
        given(o.getItems()).willReturn(List.of(items));
        return o;
    }

    private static ShopOrderItem product(long settingId, long price) {
        return ShopOrderItem.restore(null, settingId, 100L, 4L, "수주사", "근조 3단", null, 1, price, 53000L, price);
    }

    private static ShopOrder normal(long id, int daysAgo, ShopOrderItem... items) {
        return order(id, daysAgo, ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED, items);
    }

    @Test
    void 판매_상품은_같은_판매설정끼리_묶어_가장_최근_주문_단가를_준다() {
        // 순서가 섞여 들어와도 접수 시각이 늦은 쪽
        List<RecentPrices.Price> prices = RecentPrices.of(List.of(
            normal(1L, 5, product(11L, 70000)),
            normal(2L, 1, product(11L, 85000)),
            normal(3L, 3, product(12L, 60000))));

        assertThat(prices).extracting(RecentPrices.Price::saleSettingId, RecentPrices.Price::unitPrice,
                RecentPrices.Price::orderNo)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(11L, 85000L, "S-2"),
                org.assertj.core.groups.Tuple.tuple(12L, 60000L, "S-3"));
        assertThat(prices.get(0).orderedAt()).isEqualTo(NOW.minusDays(1));
    }

    @Test
    void 직접_입력은_이름과_규격으로_묶고_규격이_다르면_따로다() {
        List<RecentPrices.Price> prices = RecentPrices.of(List.of(
            normal(1L, 1, ShopOrderItem.direct(" 근조 바구니 ", "대", 1, 90000)),
            normal(2L, 2, ShopOrderItem.direct("근조 바구니", "대", 1, 80000)),
            normal(3L, 3, ShopOrderItem.direct("근조 바구니", "소", 1, 50000))));

        assertThat(prices).extracting(RecentPrices.Price::name, RecentPrices.Price::spec, RecentPrices.Price::unitPrice)
            .containsExactly(org.assertj.core.groups.Tuple.tuple("근조 바구니", "대", 90000L),
                org.assertj.core.groups.Tuple.tuple("근조 바구니", "소", 50000L));
    }

    @Test
    void 결제대기_만료_취소_주문은_빼고_정상_주문은_결제_상태와_관계없이_센다() {
        List<RecentPrices.Price> prices = RecentPrices.of(List.of(
            order(1L, 1, ShopOrderStatus.PAYMENT_PENDING, ShopCustomerOrderStatus.RECEIVED, product(11L, 10)),
            order(2L, 2, ShopOrderStatus.EXPIRED, ShopCustomerOrderStatus.CANCELLED, product(11L, 20)),
            order(3L, 3, ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.CANCELLED, product(11L, 30)),
            order(4L, 4, ShopOrderStatus.ORDERED, ShopCustomerOrderStatus.COMPLETED, product(11L, 70000)),
            order(5L, 5, ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.ON_HOLD, product(11L, 60000))));

        assertThat(prices).singleElement().satisfies(p -> {
            assertThat(p.unitPrice()).isEqualTo(70000L);
            assertThat(p.orderNo()).isEqualTo("S-4");
        });
        assertThat(RecentPrices.of(List.of())).isEmpty();
    }

    @Test
    void 자체_상품은_상품_id로_묶어_이름이_바뀌어도_같은_상품이다() {
        List<RecentPrices.Price> prices = RecentPrices.of(List.of(
            normal(1L, 1, ShopOrderItem.restore(null, null, null, null, null, "근조 3단(새 이름)", "특대", 1, 130000L, null,
                130000L, 9L)),
            normal(2L, 2, ShopOrderItem.restore(null, null, null, null, null, "근조 3단", "특대", 1, 120000L, null,
                120000L, 9L)),
            // 이름·규격이 같아도 직접 입력은 따로
            normal(3L, 3, ShopOrderItem.direct("근조 3단", "특대", 1, 100000L))));

        assertThat(prices).extracting(RecentPrices.Price::ownProductId, RecentPrices.Price::unitPrice)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(9L, 130000L),
                org.assertj.core.groups.Tuple.tuple(null, 100000L));
    }
}

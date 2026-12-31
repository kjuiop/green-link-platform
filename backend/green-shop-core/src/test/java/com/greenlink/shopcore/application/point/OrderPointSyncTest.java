package com.greenlink.shopcore.application.point;

import com.greenlink.shopcore.application.point.service.OrderPointSync;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.point.model.OrderPointPlan;
import com.greenlink.shopcore.domain.point.model.OrderPointPlanner;
import com.greenlink.shopcore.domain.point.model.PointRateSource;
import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.model.PointTransactionType;
import com.greenlink.shopcore.domain.point.model.ProductPointPolicy;
import com.greenlink.shopcore.domain.point.model.ProductPointSetting;
import com.greenlink.shopcore.domain.point.port.OrderPointPlanRepository;
import com.greenlink.shopcore.domain.point.port.PointSettingRepository;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/** 판매주문 포인트(#1207) — 요구서 검수 PT01~PT11 */
class OrderPointSyncTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 15, 0);
    private static final long BRAND = 1L;
    private static final long CUSTOMER = 3L;

    /** 저장소 흉내 */
    static class Settings implements PointSettingRepository {
        final Map<Long, Integer> customers = new HashMap<>();
        final Map<Long, ProductPointSetting> products = new HashMap<>();
        public Integer customerRate(Long brandId, Long customerId) { return customers.get(customerId); }
        public Map<Long, Integer> customerRates(Long brandId, Collection<Long> ids) {
            return ids.stream().filter(customers::containsKey).collect(Collectors.toMap(i -> i, customers::get));
        }
        public void saveCustomerRate(Long b, Long c, Integer bp, String n, LocalDateTime t) { customers.put(c, bp); }
        public Map<Long, ProductPointSetting> productSettings(Long b, Collection<Long> ids) {
            return ids.stream().distinct().filter(products::containsKey).collect(Collectors.toMap(i -> i, products::get));
        }
        public void saveProductSetting(Long b, ProductPointSetting s, LocalDateTime t) { products.put(s.productId(), s); }
        Integer brand;
        public Integer brandRate(Long b) { return brand; }
        public void saveBrandRate(Long b, Integer bp, String n, LocalDateTime t) { brand = bp; }
    }

    static class Plans implements OrderPointPlanRepository {
        final Map<Long, OrderPointPlan> rows = new HashMap<>();
        public Optional<OrderPointPlan> findByOrderId(Long id) { return Optional.ofNullable(rows.get(id)); }
        public Map<Long, Long> expectedByOrder(Collection<Long> ids) { return Map.of(); }
        public OrderPointPlan save(OrderPointPlan p) { rows.put(p.orderId(), p); return p; }
    }

    static class Points implements ShopPointRepository {
        final List<PointTransaction> rows = new ArrayList<>();
        final Map<Long, Long> balances = new HashMap<>();
        public long balanceOf(Long c) { return balances.getOrDefault(c, 0L); }
        public long increase(Long c, long a) { balances.merge(c, a, Long::sum); return balanceOf(c); }
        public OptionalLong decrease(Long c, long a) { return OptionalLong.of(increase(c, -a)); }
        public PointTransaction append(PointTransaction t) {
            if (t.dedupKey() != null && rows.stream().anyMatch(r -> t.dedupKey().equals(r.dedupKey()))) {
                throw new DataIntegrityViolationException("uk dedup");
            }
            rows.add(t);
            return t;
        }
        public boolean existsEarn(Long orderId) { return false; }
        public boolean existsDedupKey(String key) { return rows.stream().anyMatch(r -> key.equals(r.dedupKey())); }
        public List<PointTransaction> findRecent(Long b, Long c, LocalDateTime s, int l) { return rows; }
        public void moveTransactions(Long b, Long f, Long t) {}
        public List<OrderNet> orderNetsForUpdate(Long orderId) {
            Map<Long, List<PointTransaction>> by = rows.stream().filter(r -> orderId.equals(r.refOrderId()))
                .collect(Collectors.groupingBy(PointTransaction::customerId));
            return by.entrySet().stream().map(e -> new OrderNet(e.getKey(),
                e.getValue().stream().mapToLong(PointTransaction::amount).sum(), e.getValue().size())).toList();
        }
        public Map<Long, Long> orderNets(Collection<Long> ids) {
            Map<Long, Long> m = new HashMap<>();
            rows.stream().filter(r -> r.refOrderId() != null && ids.contains(r.refOrderId()))
                .forEach(r -> m.merge(r.refOrderId(), r.amount(), Long::sum));
            return m;
        }
        public List<TypeTotal> totalsByType(Long b, Long c) { return List.of(); }
        public Map<Long, Long> balancesOf(Collection<Long> ids) { return balances; }
        public long add(Long c, long d) { return increase(c, d); }
    }

    Settings settings = new Settings();
    Plans plans = new Plans();
    Points points = new Points();
    ShopDepositRepository deposits = mock(ShopDepositRepository.class);
    ShopOrderRepository orders = mock(ShopOrderRepository.class);
    OrderPointSync sync;
    Map<Long, Long> allocated = new HashMap<>();

    @BeforeEach
    void setUp() {
        sync = new OrderPointSync(plans, settings, points, deposits, orders,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        given(deposits.allocatedByOrder(anyCollection())).willAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(0);
            return ids.stream().filter(allocated::containsKey).collect(Collectors.toMap(i -> i, allocated::get));
        });
    }

    /** 직원 접수 주문 흉내 — 할인(음수 조정) 포함 */
    private ShopOrder order(long id, Long customerId, long adjustment, ShopOrderItem... items) {
        ShopOrder o = mock(ShopOrder.class);
        ShopOrderIntake intake = mock(ShopOrderIntake.class);
        given(intake.channel()).willReturn(OrderChannel.PHONE);
        given(intake.adjustmentAmount()).willReturn(adjustment);
        given(o.getId()).willReturn(id);
        given(o.getBrandId()).willReturn(BRAND);
        given(o.getOrderNo()).willReturn("S-" + id);
        given(o.getCustomerId()).willReturn(customerId);
        given(o.getIntake()).willReturn(intake);
        given(o.getItems()).willReturn(List.of(items));
        given(o.getStatus()).willReturn(ShopOrderStatus.ORDERED);
        given(o.getOrderStatus()).willReturn(ShopCustomerOrderStatus.RECEIVED);
        long total = List.of(items).stream().mapToLong(ShopOrderItem::getLineAmount).sum() + adjustment;
        given(o.getTotalAmount()).willReturn(total);
        given(orders.findByIdForUpdate(id)).willReturn(Optional.of(o));
        return o;
    }

    private static ShopOrderItem own(long productId, String name, long amount) {
        return ShopOrderItem.restore(null, null, null, null, null, name, null, 1, amount, null, amount, productId);
    }

    private static ShopOrderItem direct(String name, long amount) {
        return ShopOrderItem.direct(name, null, 1, amount);
    }

    private long balance() { return points.balanceOf(CUSTOMER); }

    private void pay(ShopOrder o, long amount) {
        allocated.put(o.getId(), amount);
        sync.afterPayment(BRAND, List.of(o.getId()));
    }

    @Test
    void 고객률이_없으면_브랜드_기본_적립률_고객률이_있으면_고객률() {
        settings.brand = 100;
        sync.afterOrderSaved(order(1L, CUSTOMER, 0, direct("꽃", 50_000)));
        assertThat(plans.rows.get(1L).expectedPoints()).isEqualTo(500);
        assertThat(plans.rows.get(1L).lines().getFirst().source()).isEqualTo(PointRateSource.BRAND);

        settings.customers.put(CUSTOMER, 300);
        sync.afterOrderSaved(order(2L, CUSTOMER, 0, direct("꽃", 50_000)));
        assertThat(plans.rows.get(2L).expectedPoints()).isEqualTo(1_500);
        assertThat(plans.rows.get(2L).lines().getFirst().source()).isEqualTo(PointRateSource.CUSTOMER);

        settings.brand = null;
        settings.customers.clear();
        sync.afterOrderSaved(order(3L, CUSTOMER, 0, direct("꽃", 50_000)));
        assertThat(plans.rows.get(3L).lines().getFirst().source()).isEqualTo(PointRateSource.NONE);
    }

    @Test
    void PT01_상품_별도_적립률이_고객률보다_먼저() {
        settings.customers.put(CUSTOMER, 200);
        settings.products.put(10L, ProductPointSetting.of(10L, ProductPointPolicy.PRODUCT_RATE, 300));
        ShopOrder o = order(1L, CUSTOMER, 0, own(10L, "A", 80_000));
        sync.afterOrderSaved(o);
        assertThat(plans.rows.get(1L).expectedPoints()).isEqualTo(2_400);
        assertThat(plans.rows.get(1L).lines().getFirst().source()).isEqualTo(PointRateSource.PRODUCT);
    }

    @Test
    void PT02_적립_제외_상품은_0포인트() {
        settings.customers.put(CUSTOMER, 400);
        settings.products.put(10L, ProductPointSetting.of(10L, ProductPointPolicy.EXCLUDED, null));
        sync.afterOrderSaved(order(1L, CUSTOMER, 0, own(10L, "A", 100_000)));
        assertThat(plans.rows.get(1L).expectedPoints()).isZero();
        assertThat(plans.rows.get(1L).lines().getFirst().source()).isEqualTo(PointRateSource.EXCLUDED);
    }

    @Test
    void PT03_PT04_직접입력과_고객률_사용_상품은_고객률() {
        settings.customers.put(CUSTOMER, 400);
        settings.products.put(11L, ProductPointSetting.of(11L, ProductPointPolicy.CUSTOMER_RATE, null));
        sync.afterOrderSaved(order(1L, CUSTOMER, 0, direct("직접 입력 화환", 50_000), own(11L, "B", 30_000)));
        OrderPointPlan p = plans.rows.get(1L);
        assertThat(p.lines()).extracting(OrderPointPlan.Line::points).containsExactly(2_000L, 1_200L);
        assertThat(p.lines()).extracting(OrderPointPlan.Line::source).containsOnly(PointRateSource.CUSTOMER);
    }

    @Test
    void PT05_혼합_주문은_줄별로_계산해_합산() {
        settings.customers.put(CUSTOMER, 200);
        settings.products.put(10L, ProductPointSetting.of(10L, ProductPointPolicy.PRODUCT_RATE, 300));
        settings.products.put(12L, ProductPointSetting.of(12L, ProductPointPolicy.PRODUCT_RATE, 0));
        sync.afterOrderSaved(order(1L, CUSTOMER, 0, own(10L, "A", 80_000), own(12L, "B", 20_000)));
        assertThat(plans.rows.get(1L).expectedPoints()).isEqualTo(2_400);
    }

    @Test
    void 고객률_미설정은_0퍼센트로_표시하고_할인은_줄_비율로_나눠_뺀다() {
        sync.afterOrderSaved(order(1L, CUSTOMER, 0, direct("A", 50_000)));
        assertThat(plans.rows.get(1L).lines().getFirst().source()).isEqualTo(PointRateSource.NONE);

        settings.customers.put(CUSTOMER, 1000);
        // 할인 10,000 → 60,000:40,000 비율로 6,000·4,000
        sync.afterOrderSaved(order(2L, CUSTOMER, -10_000, direct("A", 60_000), direct("B", 40_000)));
        assertThat(plans.rows.get(2L).lines()).extracting(OrderPointPlan.Line::baseAmount)
            .containsExactly(54_000L, 36_000L);
        assertThat(plans.rows.get(2L).expectedPoints()).isEqualTo(9_000);
        // 추가금(양수 조정)은 대상이 아니다
        sync.afterOrderSaved(order(3L, CUSTOMER, 5_000, direct("A", 10_000)));
        assertThat(plans.rows.get(3L).expectedPoints()).isEqualTo(1_000);
    }

    @Test
    void PT06_PT09_저장과_부분입금은_적립하지_않고_전액입금때_주문당_한번만() {
        settings.customers.put(CUSTOMER, 200);
        ShopOrder o = order(1L, CUSTOMER, 0, direct("A", 80_000));
        sync.afterOrderSaved(o);
        assertThat(points.rows).isEmpty();

        pay(o, 50_000);
        assertThat(points.rows).isEmpty();

        pay(o, 80_000);
        pay(o, 80_000);
        sync.afterOrderSaved(o);
        assertThat(points.rows).hasSize(1);
        assertThat(points.rows.getFirst().type()).isEqualTo(PointTransactionType.ORDER_EARN);
        assertThat(points.rows.getFirst().dedupKey()).isEqualTo("ORDER:1:1");
        assertThat(balance()).isEqualTo(1_600);
    }

    @Test
    void PT07_주문취소_입금해제는_취소_적립뒤_일부해제는_차액조정_이력은_남는다() {
        settings.customers.put(CUSTOMER, 1000);
        ShopOrder o = order(1L, CUSTOMER, 0, direct("A", 100_000));
        sync.afterOrderSaved(o);
        pay(o, 100_000);
        assertThat(balance()).isEqualTo(10_000);

        pay(o, 60_000);   // 일부 해제 → 입금 비율만큼
        assertThat(balance()).isEqualTo(6_000);
        assertThat(points.rows.get(1).type()).isEqualTo(PointTransactionType.ORDER_EARN_ADJUST);

        pay(o, 0);        // 모두 해제 → 취소
        assertThat(balance()).isZero();
        assertThat(points.rows.get(2).type()).isEqualTo(PointTransactionType.ORDER_EARN_CANCEL);

        pay(o, 40_000);   // 다시 부분 입금 — 적립 전 상태라 0
        assertThat(balance()).isZero();
        pay(o, 100_000);  // 전액 → 다시 적립
        assertThat(balance()).isEqualTo(10_000);

        given(o.getOrderStatus()).willReturn(ShopCustomerOrderStatus.CANCELLED);   // 주문 취소 → 매출 0
        sync.afterOrderSaved(o);
        assertThat(balance()).isZero();
        assertThat(points.rows.getLast().reason()).isEqualTo("주문 취소");
        assertThat(points.rows).extracting(PointTransaction::dedupKey).doesNotHaveDuplicates().hasSize(5);
    }

    @Test
    void PT08_적립률을_바꿔도_저장한_주문과_적립은_그대로_적립뒤_수정은_기존_적용률() {
        settings.customers.put(CUSTOMER, 200);
        ShopOrder o = order(1L, CUSTOMER, 0, direct("A", 80_000));
        sync.afterOrderSaved(o);
        settings.customers.put(CUSTOMER, 500);
        sync.afterOrderSaved(o);   // 진행 상태만 바뀐 저장 — 스냅샷 유지
        assertThat(plans.rows.get(1L).expectedPoints()).isEqualTo(1_600);
        pay(o, 80_000);
        assertThat(balance()).isEqualTo(1_600);

        // 적립 뒤 금액 수정(100,000, 추가분 입금) — 남은 줄은 적립 때 2% 그대로, 차액 조정
        ShopOrder revised = order(1L, CUSTOMER, 0, direct("A", 100_000));
        sync.afterOrderSaved(revised);
        assertThat(plans.rows.get(1L).lines().getFirst().rateBp()).isEqualTo(200);
        assertThat(balance()).isEqualTo(1_600);   // 미수 20,000 — 입금 비율(80%)만
        pay(revised, 100_000);
        assertThat(balance()).isEqualTo(2_000);
        assertThat(points.rows.getLast().type()).isEqualTo(PointTransactionType.ORDER_EARN_ADJUST);
    }

    @Test
    void 고객_미선택_AI_flower_주문은_적립하지_않고_고객이_바뀌면_이전_고객_몫을_취소() {
        settings.customers.put(CUSTOMER, 1000);
        settings.customers.put(4L, 1000);
        ShopOrder none = order(1L, null, 0, direct("A", 10_000));
        sync.afterOrderSaved(none);
        pay(none, 10_000);
        assertThat(points.rows).isEmpty();

        ShopOrder ai = order(2L, CUSTOMER, 0, direct("A", 10_000));
        given(ai.getIntake().channel()).willReturn(OrderChannel.AI_FLOWER);
        sync.afterOrderSaved(ai);
        pay(ai, 10_000);
        assertThat(points.rows).isEmpty();

        ShopOrder o = order(3L, CUSTOMER, 0, direct("A", 10_000));
        sync.afterOrderSaved(o);
        pay(o, 10_000);
        assertThat(balance()).isEqualTo(1_000);
        ShopOrder moved = order(3L, 4L, 0, direct("A", 10_000));
        sync.afterOrderSaved(moved);
        assertThat(balance()).isZero();
        assertThat(points.balanceOf(4L)).isEqualTo(1_000);
    }

    @Test
    void PT11_다른_업체_주문은_건드리지_않는다() {
        settings.customers.put(CUSTOMER, 1000);
        ShopOrder o = order(1L, CUSTOMER, 0, direct("A", 10_000));
        sync.afterOrderSaved(o);
        allocated.put(1L, 10_000L);
        sync.afterPayment(2L, List.of(1L));
        assertThat(points.rows).isEmpty();
    }

    @Test
    void 대상_금액_계산은_남는_원을_큰_줄부터_나눈다() {
        OrderPointPlan p = OrderPointPlanner.plan(1L, BRAND, CUSTOMER,
            List.of(new OrderPointPlanner.Item("a", "A", null, 10_001), new OrderPointPlanner.Item("b", "B", null, 10_000),
                new OrderPointPlanner.Item("c", "C", null, 10_000)), -10, 10_000, Map.of(), Map.of());
        assertThat(p.lines().stream().mapToLong(OrderPointPlan.Line::baseAmount).sum()).isEqualTo(29_991);
        assertThat(OrderPointPlanner.target(100, true, 1000, 999, false)).isZero();
        assertThat(OrderPointPlanner.target(100, true, 1000, 1000, false)).isEqualTo(100);
        assertThat(OrderPointPlanner.target(100, true, 1000, 500, true)).isEqualTo(50);
    }
}

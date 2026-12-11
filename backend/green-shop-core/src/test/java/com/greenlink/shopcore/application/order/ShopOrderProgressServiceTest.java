package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.service.ShopOrderProgressApplier;
import com.greenlink.shopcore.application.order.service.ShopOrderProgressService;
import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderProgressServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);

    @Mock ShopOrderRepository orderRepository;
    @Mock OnurimOrderGateway gateway;
    @Mock ShopPointLedger pointLedger;

    private ShopOrderProgressService service() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        return new ShopOrderProgressService(orderRepository, gateway,
            new ShopOrderProgressApplier(orderRepository, pointLedger, clock, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)), clock);
    }

    private static ShopOrder ordered() {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 60000L, true, "가게", "상품", null, 0, null,
            50000, true, false, true, true, NOW);
        ShopOrder placed = ShopOrder.place(1L, 7L, "S-20261205-ABC234", new ShopOrderDetails("홍", "01012345678", "김",
            null, "주소", null, NOW.plusDays(1), null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null),
            List.of(ShopOrderItem.of(s, 1)), NOW.minusMinutes(5), 30);
        ShopOrder o = ShopOrder.restore(5L, 0L, placed.getOrderNo(), 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            placed.getDetails(), placed.getTotalAmount(), placed.getExpiresAt(), placed.getCreatedAt(), placed.getItems());
        o.markPaid(NOW.minusMinutes(3));
        o.markOrdered(500L, "DF-500");
        return o;
    }

    @Test
    void 열_때_온우림_상태를_가져와_시각과_함께_저장한다() {
        ShopOrder o = ordered();
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
        given(gateway.status("S-20261205-ABC234")).willReturn(Optional.of(
            new OnurimOrderGateway.Status("ACCEPTED", NOW.minusMinutes(1), null)));

        service().refresh(5L);

        assertThat(o.getProgress().status()).isEqualTo("ACCEPTED");
        assertThat(o.getProgress().acceptedAt()).isEqualTo(NOW.minusMinutes(1));
        assertThat(o.getProgress().checkedAt()).isEqualTo(NOW);
        verify(orderRepository).save(o);
    }

    @Test
    void 다시_발주한_주문은_새_참조번호로_묻는다() {
        ShopOrder o = ordered().withOnurimRef("S-20261205-ABC234-2");
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
        given(gateway.status("S-20261205-ABC234-2")).willReturn(Optional.of(
            new OnurimOrderGateway.Status("ACCEPTED", NOW.minusMinutes(1), null)));

        service().refresh(5L);

        verify(gateway).status("S-20261205-ABC234-2");
        verify(gateway, never()).status("S-20261205-ABC234");
        assertThat(o.getProgress().status()).isEqualTo("ACCEPTED");
    }

    @Test
    void 일분_안에_확인했거나_끝난_주문은_다시_묻지_않는다() {
        ShopOrder recent = ordered();
        recent.applyProgress(new OnurimProgress("ACCEPTED", NOW, null, NOW.minusSeconds(30)));
        given(orderRepository.findById(5L)).willReturn(Optional.of(recent));
        service().refresh(5L);

        ShopOrder done = ordered();
        done.applyProgress(new OnurimProgress("DELIVERED", NOW, NOW, NOW.minusDays(1)));
        given(orderRepository.findById(5L)).willReturn(Optional.of(done));
        service().refresh(5L);

        verify(gateway, never()).status(anyString());
    }

    @Test
    void 온우림_실패나_연결_없음은_마지막_상태를_그대로_둔다() {
        ShopOrder o = ordered();
        o.applyProgress(new OnurimProgress("PENDING", null, null, NOW.minusMinutes(5)));
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
        given(gateway.status(anyString())).willThrow(new OnurimOrderException(true, null, "IOException"));
        service().refresh(5L);

        org.mockito.BDDMockito.willReturn(Optional.empty()).given(gateway).status(anyString());
        service().refresh(5L);

        assertThat(o.getProgress().status()).isEqualTo("PENDING");
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 스케줄러는_진행_중_주문을_범위로_찾아_확인하고_한_건_오류에도_계속한다() {
        ShopOrder a = ordered();
        ShopOrder b = ShopOrder.restore(6L, 0L, "S-20261205-XYZ789", 1L, 7L, ShopOrderStatus.ORDERED, a.getDetails(),
            a.getTotalAmount(), a.getExpiresAt(), a.getCreatedAt(), a.getItems());
        given(orderRepository.findProgressDue(NOW.minusDays(2), NOW.plusDays(7), NOW.minusMinutes(10), 100))
            .willReturn(List.of(a, b));
        given(gateway.status("S-20261205-ABC234")).willThrow(new IllegalStateException("boom"));
        given(gateway.status("S-20261205-XYZ789")).willReturn(Optional.of(new OnurimOrderGateway.Status("DELIVERED", null, NOW)));
        given(orderRepository.findById(6L)).willReturn(Optional.of(b));

        assertThat(service().refreshDue()).isEqualTo(2);
        assertThat(b.getProgress().status()).isEqualTo("DELIVERED");
    }

    @Test
    void 이번에_배송_완료가_되면_같은_반영에서_포인트를_적립한다() {
        ShopOrder o = ordered();
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
        given(gateway.status("S-20261205-ABC234")).willReturn(Optional.of(
            new OnurimOrderGateway.Status("DELIVERED", NOW.minusHours(2), NOW.minusMinutes(1))));

        service().refresh(5L);

        verify(orderRepository).save(o);
        verify(pointLedger).earnForDelivery(o, NOW);
    }

    @Test
    void 배송_완료가_아닌_진행_변경은_적립하지_않는다() {
        ShopOrder o = ordered();
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
        given(gateway.status("S-20261205-ABC234")).willReturn(Optional.of(
            new OnurimOrderGateway.Status("ACCEPTED", NOW.minusMinutes(1), null)));

        service().refresh(5L);

        verify(pointLedger, never()).earnForDelivery(any(), any());
    }

    @Test
    void 이미_배송_완료였던_주문을_다시_반영해도_적립하지_않는다() {
        ShopOrder o = ordered();
        o.applyProgress(new OnurimProgress("DELIVERED", NOW.minusHours(2), NOW.minusHours(1), NOW.minusHours(1)));
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));

        new ShopOrderProgressApplier(orderRepository, pointLedger, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE),
            org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class))
            .apply(5L, new OnurimProgress("DELIVERED", NOW.minusHours(2), NOW.minusHours(1), NOW));

        verify(pointLedger, never()).earnForDelivery(any(), any());
    }

    // ── 수주거절 후 계속 추적(#1070) ──

    private ShopOrder rejectedAt(LocalDateTime checkedAt) {
        ShopOrder o = ordered();
        o.applyProgress(new OnurimProgress("REJECTED", null, null, checkedAt, "처음가게"));
        return o;
    }

    @Test
    void 수주거절_주문도_열면_다시_확인하고_수주사를_바꿔_발주대기가_되면_반영한다() {
        ShopOrder o = rejectedAt(NOW.minusMinutes(2));
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
        given(gateway.status("S-20261205-ABC234")).willReturn(Optional.of(
            new OnurimOrderGateway.Status("PENDING", null, null, "새가게")));

        service().refresh(5L);

        assertThat(o.getProgress().status()).isEqualTo("PENDING");
        assertThat(o.getProgress().vendorName()).isEqualTo("새가게");
        assertThat(o.customerProgress()).isEqualTo(com.greenlink.shopcore.domain.order.model.CustomerProgress.WAITING);
        verify(orderRepository).save(o);
    }

    @Test
    void 수주거절_후_다른_가게가_배송_완료하면_한_번_적립한다() {
        ShopOrder o = rejectedAt(NOW.minusMinutes(2));
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
        given(gateway.status("S-20261205-ABC234")).willReturn(Optional.of(
            new OnurimOrderGateway.Status("DELIVERED", NOW.minusHours(2), NOW.minusMinutes(1), "새가게")));

        service().refresh(5L);
        service().refresh(5L);

        assertThat(o.getProgress().status()).isEqualTo("DELIVERED");
        verify(pointLedger).earnForDelivery(o, NOW);
    }

    @Test
    void 배송_완료와_취소는_열어도_다시_묻지_않는다() {
        for (String settled : List.of("DELIVERED", "CANCELLED")) {
            ShopOrder o = ordered();
            o.applyProgress(new OnurimProgress(settled, null, null, NOW.minusHours(1)));
            given(orderRepository.findById(5L)).willReturn(Optional.of(o));

            service().refresh(5L);
        }
        verify(gateway, never()).status(any());
    }
}

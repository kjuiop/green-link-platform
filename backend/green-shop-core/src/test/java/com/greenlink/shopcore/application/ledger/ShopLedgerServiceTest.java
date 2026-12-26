package com.greenlink.shopcore.application.ledger;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.ledger.service.ShopLedgerService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.MonthlyLedger;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopLedgerServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 9, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock ShopLedgerRepository ledgerRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock BrandAccessUseCase brandAccess;
    @Mock com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository depositRepository;

    ShopLedgerService service;

    @BeforeEach
    void setUp() {
        service = new ShopLedgerService(ledgerRepository, orderRepository, brandAccess, depositRepository);
    }

    private static ShopOrder order(long id, String no) {
        return ShopOrder.restore(id, 0L, no, 1L, 7L, ShopOrderStatus.NOT_DISPATCHED,
                new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "주소", null, NOW.plusDays(1), null, null,
                    "장례식장", "서울", "종로구", "FUNERAL", null), 100000L, null, NOW.minusDays(id),
                List.of(ShopOrderItem.restore(31L, null, null, null, null, "근조", null, 1, 100000L, null, 100000L, 12L)))
            .withIntake(null, ShopCustomerOrderStatus.RECEIVED, NOW, "직원");
    }

    @Test
    void 월_합계는_그_달_기록_합_원가_미등록이_있으면_이익_확정_아님() {
        LocalDateTime from = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2027, 1, 1, 0, 0);
        Map<Long, OrderLedger.Totals> inMonth = new LinkedHashMap<>();
        inMonth.put(5L, new OrderLedger.Totals(100000, 70000));   // 판매 10만·원가 7만
        inMonth.put(6L, new OrderLedger.Totals(50000, 0));        // 원가 미등록
        inMonth.put(4L, new OrderLedger.Totals(-30000, 0));       // 지난 달 주문을 이번 달 취소(차감)
        given(ledgerRepository.sumByOrder(1L, from, to)).willReturn(inMonth);
        given(ledgerRepository.totalsOf(inMonth.keySet())).willReturn(Map.of(
            5L, new OrderLedger.Totals(100000, 70000),
            6L, new OrderLedger.Totals(50000, 0),
            4L, new OrderLedger.Totals(0, 0)));
        given(orderRepository.findAllByBrandIdAndIdIn(1L, List.of(6L, 5L)))
            .willReturn(List.of(order(5L, "S-5"), order(6L, "S-6")));
        given(depositRepository.sumActiveAmount(1L, java.time.LocalDate.of(2026, 12, 1), java.time.LocalDate.of(2027, 1, 1)))
            .willReturn(80000L);

        MonthlyLedger m = service.monthly(PARTNER, 1L, YearMonth.of(2026, 12), 0, 2);

        assertThat(m.sale()).isEqualTo(120000);
        assertThat(m.cost()).isEqualTo(70000);
        assertThat(m.grossProfit()).isEqualTo(50000);
        assertThat(m.costMissingCount()).isEqualTo(1);     // 취소돼 누적 0 인 주문은 미등록 아님
        assertThat(m.profitConfirmed()).isFalse();
        assertThat(m.orderCount()).isEqualTo(3);
        assertThat(m.depositTotal()).isEqualTo(80000);    // 입금은 입금일 기준(매출월과 따로)
        assertThat(m.rows()).extracting(MonthlyLedger.Row::orderNo).containsExactly("S-6", "S-5");   // 최근 주문 먼저
        assertThat(m.rows().get(1).total().profit()).isEqualTo(30000);
        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
    }

    @Test
    void 기록이_없는_달은_빈_장부() {
        given(ledgerRepository.sumByOrder(any(), any(), any())).willReturn(Map.of());

        MonthlyLedger m = service.monthly(PARTNER, 1L, YearMonth.of(2026, 11), 0, 50);

        assertThat(m.sale()).isZero();
        assertThat(m.profitConfirmed()).isTrue();
        assertThat(m.rows()).isEmpty();
        verify(orderRepository, never()).findAllByBrandIdAndIdIn(any(), any());
    }

    @Test
    void 다른_브랜드는_볼_수_없다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.monthly(PARTNER, 2L, YearMonth.of(2026, 12), 0, 50))
            .isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.orderTotals(PARTNER, 2L, 5L)).isInstanceOf(ShopBusinessException.class);
        verify(ledgerRepository, never()).sumByOrder(any(), any(), any());
    }

    @Test
    void 주문_누적은_브랜드_안_주문만() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order(5L, "S-5")));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 70000));

        assertThat(service.orderTotals(PARTNER, 1L, 5L).profit()).isEqualTo(30000);
        assertThatThrownBy(() -> service.orderTotals(PARTNER, 1L, 9L))
            .extracting(e -> ((ShopBusinessException) e).getErrorCode()).isEqualTo(ShopErrorCode.ORDER_MANAGE_NOT_FOUND);
    }

    @Test
    void 기록기는_지금까지_합과의_차액만_쌓는다() {
        ShopLedgerRecorder recorder = new ShopLedgerRecorder(ledgerRepository,
            org.mockito.Mockito.mock(com.greenlink.shopcore.application.point.service.OrderPointSync.class),
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(80000, 0));

        recorder.sync(order(5L, "S-5"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LedgerEntry>> saved = ArgumentCaptor.forClass(List.class);
        verify(ledgerRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).singleElement().satisfies(e -> {
            assertThat(e.amount()).isEqualTo(20000);
            assertThat(e.occurredAt()).isEqualTo(NOW);
        });

        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));
        recorder.sync(order(5L, "S-5"));
        verify(ledgerRepository).saveAll(any());   // 두 번째는 차액 0 — 저장 없음
    }
}

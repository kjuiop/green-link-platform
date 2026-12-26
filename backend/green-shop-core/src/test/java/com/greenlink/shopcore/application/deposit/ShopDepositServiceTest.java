package com.greenlink.shopcore.application.deposit;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.AllocationLine;
import com.greenlink.shopcore.application.deposit.dto.CustomerStatementView;
import com.greenlink.shopcore.application.deposit.dto.DepositCommand;
import com.greenlink.shopcore.application.deposit.dto.DepositView;
import com.greenlink.shopcore.application.deposit.dto.OrderDepositView;
import com.greenlink.shopcore.application.deposit.service.ShopDepositService;
import com.greenlink.shopcore.application.deposit.service.ShopDepositWriter;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.deposit.model.DepositAllocation;
import com.greenlink.shopcore.domain.deposit.model.DepositMethod;
import com.greenlink.shopcore.domain.deposit.model.DepositStatus;
import com.greenlink.shopcore.domain.deposit.model.ReceivableStatus;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.LedgerKind;
import com.greenlink.shopcore.domain.ledger.model.LedgerReason;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopDepositServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 9, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock ShopDepositRepository depositRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock ShopLedgerRepository ledgerRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopBrandRepository brandRepository;
    @Mock BrandAccessUseCase brandAccess;
    @Mock IdentityVerifier identityVerifier;
    @Mock AuditRecorder audit;

    ShopDepositService service;

    @BeforeEach
    void setUp() {
        ShopDepositWriter writer = new ShopDepositWriter(depositRepository, orderRepository, ledgerRepository, audit,
            org.mockito.Mockito.mock(com.greenlink.shopcore.application.point.service.OrderPointSync.class));
        service = new ShopDepositService(writer, depositRepository, orderRepository, ledgerRepository,
            customerRepository, brandRepository, brandAccess, identityVerifier,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        given(depositRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(depositRepository.allocatedByOrder(any())).willReturn(Map.of());
        given(identityVerifier.getAccounts(any())).willReturn(List.of());
    }

    private static ShopOrder order(long id, long brandId, OrderChannel channel) {
        ShopOrder o = ShopOrder.restore(id, 0L, "S-" + id, brandId, 7L, ShopOrderStatus.NOT_DISPATCHED,
            new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "주소", null, NOW.plusDays(1), null, null,
                "장례식장", "서울", "종로구", "FUNERAL", null), 100000L, null, NOW.minusDays(id),
            List.of(ShopOrderItem.restore(31L, null, null, null, null, "근조", null, 1, 100000L, null, 100000L, 12L)));
        ShopOrderIntake intake = channel == OrderChannel.AI_FLOWER ? null
            : new ShopOrderIntake(channel, 10L, "직원", null, null, null, null, null, 0, null, null);
        return o.withIntake(intake, ShopCustomerOrderStatus.RECEIVED, null, null);
    }

    private void orders(ShopOrder... list) {
        for (ShopOrder o : list) {
            given(orderRepository.findByIdForUpdate(o.getId())).willReturn(Optional.of(o));
            given(orderRepository.findByIdAndBrandId(o.getId(), o.getBrandId())).willReturn(Optional.of(o));
        }
    }

    private void sales(Map<Long, Long> sale) {
        Map<Long, OrderLedger.Totals> t = new java.util.HashMap<>();
        sale.forEach((id, v) -> t.put(id, new OrderLedger.Totals(v, 0)));
        given(ledgerRepository.totalsOf(any(java.util.Collection.class))).willReturn(t);
    }

    private static DepositCommand command(long amount, AllocationLine... lines) {
        return new DepositCommand(null, TODAY, DepositMethod.TRANSFER, amount, "홍길동", null, List.of(lines));
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOf(ShopBusinessException.class)
            .satisfies(e -> assertThat(((ShopBusinessException) e).getErrorCode()).isEqualTo(code));
    }

    @Test
    void 입금을_여러_주문에_배분하고_주문은_id_순으로_잠근다() {
        orders(order(6L, 1L, OrderChannel.PHONE), order(5L, 1L, OrderChannel.PHONE));
        sales(Map.of(5L, 100000L, 6L, 50000L));
        given(depositRepository.allocatedByOrder(any())).willReturn(Map.of(5L, 40000L));

        DepositView v = service.register(PARTNER, 1L,
            command(200000, new AllocationLine(6L, 50000), new AllocationLine(5L, 60000)));

        assertThat(v.deposit().allocatedAmount()).isEqualTo(110000);
        assertThat(v.deposit().unallocatedAmount()).isEqualTo(90000);
        InOrder lock = inOrder(orderRepository);
        lock.verify(orderRepository).findByIdForUpdate(5L);
        lock.verify(orderRepository).findByIdForUpdate(6L);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.DEPOSIT_CREATE);
        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
    }

    @Test
    void 배분_없이_등록하면_전액_미배분() {
        DepositView v = service.register(PARTNER, 1L, command(50000));

        assertThat(v.deposit().unallocatedAmount()).isEqualTo(50000);
        verify(orderRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void 주문_미수금보다_많이_배분하면_거부하고_저장하지_않는다() {
        orders(order(5L, 1L, OrderChannel.PHONE));
        sales(Map.of(5L, 100000L));
        given(depositRepository.allocatedByOrder(any())).willReturn(Map.of(5L, 40000L));   // 미수 6만

        assertCode(() -> service.register(PARTNER, 1L, command(200000, new AllocationLine(5L, 60001))),
            ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
        verify(depositRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 같은_주문_줄은_합쳐서_미수_한도를_본다() {
        orders(order(5L, 1L, OrderChannel.PHONE));
        sales(Map.of(5L, 100000L));

        assertCode(() -> service.register(PARTNER, 1L,
                command(200000, new AllocationLine(5L, 60000), new AllocationLine(5L, 40001))),
            ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
        DepositView ok = service.register(PARTNER, 1L,
            command(200000, new AllocationLine(5L, 60000), new AllocationLine(5L, 40000)));
        assertThat(ok.deposit().getAllocations()).singleElement()
            .satisfies(a -> assertThat(a.amount()).isEqualTo(100000));
    }

    @Test
    void AI_flower_주문과_다른_브랜드_주문에는_배분할_수_없다() {
        orders(order(5L, 1L, OrderChannel.AI_FLOWER), order(8L, 2L, OrderChannel.PHONE));
        sales(Map.of(5L, 100000L, 8L, 100000L));

        assertCode(() -> service.register(PARTNER, 1L, command(100000, new AllocationLine(5L, 10000))),
            ShopErrorCode.DEPOSIT_ORDER_PG);
        assertCode(() -> service.register(PARTNER, 1L, command(100000, new AllocationLine(8L, 10000))),
            ShopErrorCode.ORDER_MANAGE_NOT_FOUND);
        verify(depositRepository, never()).save(any());
    }

    @Test
    void 매출이_없는_주문_취소된_주문에는_배분할_수_없다() {
        orders(order(5L, 1L, OrderChannel.PHONE));
        sales(Map.of());

        assertCode(() -> service.register(PARTNER, 1L, command(100000, new AllocationLine(5L, 1))),
            ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
    }

    @Test
    void 다른_브랜드_고객이면_등록_거부() {
        given(customerRepository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.empty());

        assertCode(() -> service.register(PARTNER, 1L,
                new DepositCommand(3L, TODAY, DepositMethod.CASH, 1000, null, null, List.of())),
            ShopErrorCode.CUSTOMER_NOT_FOUND);
    }

    @Test
    void 권한_없는_브랜드는_거부하고_아무것도_하지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.register(PARTNER, 2L, command(1000))).isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.cancel(PARTNER, 2L, 9L, "사유")).isInstanceOf(ShopBusinessException.class);
        verify(depositRepository, never()).save(any());
        verify(depositRepository, never()).findByIdForUpdate(any());
    }

    private ShopDeposit existing(long brandId, long amount, DepositAllocation... allocations) {
        ShopDeposit d = ShopDeposit.restore(9L, brandId, 7L, null, TODAY, DepositMethod.TRANSFER, amount, null, null,
            10L, "직원", DepositStatus.ACTIVE, null, null, NOW, List.of(allocations), List.of());
        given(depositRepository.findByIdForUpdate(9L)).willReturn(Optional.of(d));
        return d;
    }

    @Test
    void 미배분_잔액을_나중에_다른_주문에_배분한다() {
        existing(1L, 100000, new DepositAllocation(21L, 9L, 5L, 70000, NOW, null));
        orders(order(6L, 1L, OrderChannel.PHONE));
        sales(Map.of(6L, 50000L));

        DepositView v = service.allocate(PARTNER, 1L, 9L, List.of(new AllocationLine(6L, 30000)));

        assertThat(v.deposit().unallocatedAmount()).isZero();
        assertCode(() -> service.allocate(PARTNER, 1L, 9L, List.of(new AllocationLine(6L, 1))),
            ShopErrorCode.DEPOSIT_EXCEEDS_AMOUNT);
        assertCode(() -> service.allocate(PARTNER, 1L, 9L, List.of()), ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
    }

    @Test
    void 다른_브랜드_입금은_찾을_수_없다() {
        existing(2L, 100000);

        assertCode(() -> service.cancel(PARTNER, 1L, 9L, "사유"), ShopErrorCode.DEPOSIT_NOT_FOUND);
        assertCode(() -> service.allocate(PARTNER, 1L, 9L, List.of(new AllocationLine(5L, 1))),
            ShopErrorCode.DEPOSIT_NOT_FOUND);
    }

    @Test
    void 입금을_취소하면_배분이_무효가_되고_감사_로그가_남는다() {
        existing(1L, 100000, new DepositAllocation(21L, 9L, 5L, 70000, NOW, null));

        DepositView v = service.cancel(PARTNER, 1L, 9L, "중복 등록");

        assertThat(v.deposit().getStatus()).isEqualTo(DepositStatus.CANCELLED);
        assertThat(v.deposit().allocatedAmount()).isZero();
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.DEPOSIT_CANCEL);
    }

    @Test
    void 배분_해제는_감사_로그를_남긴다() {
        existing(1L, 100000, new DepositAllocation(21L, 9L, 5L, 70000, NOW, null));

        DepositView v = service.release(PARTNER, 1L, 9L, 21L);

        assertThat(v.deposit().unallocatedAmount()).isEqualTo(100000);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.DEPOSIT_RELEASE);
    }

    @Test
    void 주문_입금_상태는_장부_매출과_유효_배분으로_계산한다() {
        orders(order(5L, 1L, OrderChannel.PHONE), order(6L, 1L, OrderChannel.AI_FLOWER));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));
        given(ledgerRepository.totalsOf(6L)).willReturn(new OrderLedger.Totals(80000, 0));
        given(depositRepository.allocatedByOrder(List.of(5L))).willReturn(Map.of(5L, 40000L));
        given(depositRepository.allocationsOfOrder(any())).willReturn(List.of());

        OrderDepositView partial = service.order(PARTNER, 1L, 5L);
        OrderDepositView pg = service.order(PARTNER, 1L, 6L);

        assertThat(partial.status()).isEqualTo(ReceivableStatus.PARTIAL);
        assertThat(partial.receivable().outstanding()).isEqualTo(60000);
        assertThat(pg.status()).isEqualTo(ReceivableStatus.PG);
    }

    private static ShopDeposit listed(long id, Long customerId, long amount) {
        return ShopDeposit.restore(id, 1L, 7L, customerId, TODAY, DepositMethod.CASH, amount, null, null, 10L, null,
            DepositStatus.ACTIVE, null, null, NOW, List.of(), List.of());
    }

    @Test
    void 입금_목록은_고객_미지정_입금만_있어도_보인다() {
        given(depositRepository.findByReceivedOn(1L, TODAY.withDayOfMonth(1), TODAY.withDayOfMonth(1).plusMonths(1), 0, 50))
            .willReturn(new com.greenlink.shopcore.domain.deposit.model.ShopDepositPage(List.of(listed(9L, null, 70000)), 1, 70000));

        var list = service.monthly(PARTNER, 1L, java.time.YearMonth.from(TODAY), 0, 50);

        assertThat(list.items()).singleElement().satisfies(v -> {
            assertThat(v.customerName()).isNull();
            assertThat(v.deposit().getAmount()).isEqualTo(70000);
        });
        assertThat(list.totalAmount()).isEqualTo(70000);
        verify(customerRepository, never()).findAllByBrandIdAndIdIn(any(), any());
    }

    @Test
    void 입금_목록은_고객_있음_없음이_섞여도_이름을_붙인다() {
        given(depositRepository.findByReceivedOn(1L, TODAY.withDayOfMonth(1), TODAY.withDayOfMonth(1).plusMonths(1), 0, 50))
            .willReturn(new com.greenlink.shopcore.domain.deposit.model.ShopDepositPage(
                List.of(listed(9L, 3L, 50000), listed(10L, null, 20000)), 2, 70000));
        ShopCustomer customer = mock(ShopCustomer.class);
        given(customer.getId()).willReturn(3L);
        given(customer.getName()).willReturn("홍길동");
        given(customerRepository.findAllByBrandIdAndIdIn(1L, java.util.Set.of(3L))).willReturn(List.of(customer));

        var list = service.monthly(PARTNER, 1L, java.time.YearMonth.from(TODAY), 0, 50);

        assertThat(list.items()).extracting(DepositView::customerName).containsExactly("홍길동", null);
    }

    @Test
    void 거래_장부는_날짜순_매출_더하기_입금_빼기로_잔액을_쌓는다() {
        ShopCustomer customer = mock(ShopCustomer.class);
        given(customer.getName()).willReturn("홍길동");
        given(customerRepository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(customer));
        given(ledgerRepository.customerSales(1L, 3L)).willReturn(List.of(
            new LedgerEntry(1L, 1L, 7L, 5L, 3L, LedgerKind.SALE, 100000, LedgerReason.RECOGNIZED, NOW.minusDays(2)),
            new LedgerEntry(2L, 1L, 7L, 6L, 3L, LedgerKind.SALE, 50000, LedgerReason.RECOGNIZED, NOW.plusHours(3)),
            new LedgerEntry(3L, 1L, 7L, 5L, 3L, LedgerKind.SALE, -10000, LedgerReason.ADJUSTED, NOW.minusDays(1))));
        ShopDeposit active = ShopDeposit.restore(9L, 1L, 7L, 3L, TODAY, DepositMethod.TRANSFER, 120000, "홍길동", null,
            10L, null, DepositStatus.ACTIVE, null, null, NOW, List.of(), List.of());
        ShopDeposit cancelled = ShopDeposit.restore(10L, 1L, 7L, 3L, TODAY, DepositMethod.CASH, 999999, null, null,
            10L, null, DepositStatus.CANCELLED, "중복", NOW, NOW, List.of(), List.of());
        given(depositRepository.findByCustomer(1L, 3L)).willReturn(List.of(active, cancelled));
        given(orderRepository.findAllByBrandIdAndIdIn(any(), any()))
            .willReturn(List.of(order(5L, 1L, OrderChannel.PHONE), order(6L, 1L, OrderChannel.PHONE)));

        CustomerStatementView s = service.customerStatement(PARTNER, 1L, 3L);

        // 같은 날(오늘): 오후 매출이 오전 0시 입금보다 먼저 — 잠깐 음수로 보이지 않게
        assertThat(s.lines()).extracting(CustomerStatementView.Line::amount)
            .containsExactly(100000L, -10000L, 50000L, -120000L);
        assertThat(s.lines()).extracting(CustomerStatementView.Line::balance)
            .containsExactly(100000L, 90000L, 140000L, 20000L);
        assertThat(s.saleTotal()).isEqualTo(140000);
        assertThat(s.depositTotal()).isEqualTo(120000);
        assertThat(s.balance()).isEqualTo(20000);
        assertThat(s.lines().getFirst().label()).isEqualTo("S-5");
    }

    // ---- #1119 선수금 ----

    private ShopDeposit prepaidDeposit(long id, long amount, DepositAllocation... allocations) {
        return ShopDeposit.restore(id, 1L, 7L, 3L, TODAY.minusDays(10 - id), DepositMethod.TRANSFER, amount, null, null,
            10L, null, DepositStatus.ACTIVE, null, null, NOW, List.of(allocations), List.of());
    }

    private ShopOrder customerOrder(long id, Long customerId) {
        ShopOrder o = order(id, 1L, OrderChannel.PHONE).withCustomer(customerId);
        given(orderRepository.findByIdForUpdate(id)).willReturn(Optional.of(o));
        given(orderRepository.findByIdAndBrandId(id, 1L)).willReturn(Optional.of(o));
        return o;
    }

    @Test
    void 선수금_50만에서_10만을_쓰면_잔여_40만이고_새_입금은_없다_T016() {
        customerOrder(5L, 3L);
        ShopDeposit d = prepaidDeposit(1L, 500000);
        given(depositRepository.lockPrepaidDeposits(1L, 3L)).willReturn(List.of(d));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));

        long used = service.usePrepaid(PARTNER, 1L, 5L, null);

        assertThat(used).isEqualTo(100000);
        assertThat(d.allocatedAmount()).isEqualTo(100000);
        assertThat(d.unallocatedAmount()).isEqualTo(400000);
        verify(depositRepository).save(d);   // 기존 입금에 배분만 — 새 입금(id 없음) 저장 없음
        verify(depositRepository, never()).save(org.mockito.ArgumentMatchers.argThat(x -> x.getId() == null));
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.DEPOSIT_PREPAID_USE);
    }

    @Test
    void 선수금은_오래된_입금부터_쓰고_입금을_주문보다_먼저_잠근다() {
        customerOrder(5L, 3L);
        ShopDeposit older = prepaidDeposit(1L, 100000, new DepositAllocation(21L, 1L, 8L, 70000, NOW, null));   // 미배분 3만
        ShopDeposit newer = prepaidDeposit(2L, 50000);
        given(depositRepository.lockPrepaidDeposits(1L, 3L)).willReturn(List.of(older, newer));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));
        given(depositRepository.allocatedByOrder(List.of(5L))).willReturn(Map.of(5L, 40000L));   // 미수 6만

        long used = service.usePrepaid(PARTNER, 1L, 5L, null);

        assertThat(used).isEqualTo(60000);
        assertThat(older.unallocatedAmount()).isZero();
        assertThat(newer.unallocatedAmount()).isEqualTo(20000);
        InOrder lock = inOrder(depositRepository, orderRepository);
        lock.verify(depositRepository).lockPrepaidDeposits(1L, 3L);
        lock.verify(orderRepository).findByIdForUpdate(5L);
    }

    @Test
    void 선수금이_미수보다_적으면_선수금만큼만_쓰고_요청이_미수_선수금을_넘으면_거부() {
        customerOrder(5L, 3L);
        given(depositRepository.lockPrepaidDeposits(1L, 3L)).willAnswer(inv -> List.of(prepaidDeposit(1L, 30000)));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));

        assertThat(service.usePrepaid(PARTNER, 1L, 5L, null)).isEqualTo(30000);
        assertCode(() -> service.usePrepaid(PARTNER, 1L, 5L, 100001L), ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
        assertCode(() -> service.usePrepaid(PARTNER, 1L, 5L, 30001L), ShopErrorCode.DEPOSIT_EXCEEDS_AMOUNT);
        assertCode(() -> service.usePrepaid(PARTNER, 1L, 5L, 0L), ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
    }

    @Test
    void 선수금이_없거나_고객_없는_주문_AI_flower_주문은_거부() {
        customerOrder(5L, 3L);
        given(depositRepository.lockPrepaidDeposits(1L, 3L)).willReturn(List.of());
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));
        assertCode(() -> service.usePrepaid(PARTNER, 1L, 5L, null), ShopErrorCode.DEPOSIT_NO_PREPAID);

        customerOrder(6L, null);
        assertCode(() -> service.usePrepaid(PARTNER, 1L, 6L, null), ShopErrorCode.DEPOSIT_ORDER_NO_CUSTOMER);

        ShopOrder pg = order(7L, 1L, OrderChannel.AI_FLOWER).withCustomer(3L);
        given(orderRepository.findByIdAndBrandId(7L, 1L)).willReturn(Optional.of(pg));
        assertCode(() -> service.usePrepaid(PARTNER, 1L, 7L, null), ShopErrorCode.DEPOSIT_ORDER_PG);
        verify(depositRepository, never()).save(any());
    }

    @Test
    void 미수가_없는_주문에는_선수금을_쓰지_않는다() {
        customerOrder(5L, 3L);
        given(depositRepository.lockPrepaidDeposits(1L, 3L)).willReturn(List.of(prepaidDeposit(1L, 30000)));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));
        given(depositRepository.allocatedByOrder(List.of(5L))).willReturn(Map.of(5L, 100000L));

        assertCode(() -> service.usePrepaid(PARTNER, 1L, 5L, null), ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
    }

    @Test
    void 환불을_기록하면_감사_로그가_남는다() {
        existing(1L, 100000);

        DepositView v = service.refund(PARTNER, 1L, 9L,
            new com.greenlink.shopcore.application.deposit.dto.RefundCommand(TODAY, DepositMethod.TRANSFER, 30000, "과입금"));

        assertThat(v.deposit().refundedAmount()).isEqualTo(30000);
        assertThat(v.deposit().unallocatedAmount()).isEqualTo(70000);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.DEPOSIT_REFUND);
    }

    @Test
    void 고객_지정은_브랜드_고객만_되고_감사_로그를_남긴다() {
        existing(1L, 100000);
        given(customerRepository.findByIdAndBrandId(4L, 1L)).willReturn(Optional.empty());
        assertCode(() -> service.assignCustomer(PARTNER, 1L, 9L, 4L), ShopErrorCode.CUSTOMER_NOT_FOUND);
        verify(depositRepository, never()).findByIdForUpdate(any());

        given(customerRepository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(mock(ShopCustomer.class)));
        DepositView v = service.assignCustomer(PARTNER, 1L, 9L, 3L);

        assertThat(v.deposit().getCustomerId()).isEqualTo(3L);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.DEPOSIT_CUSTOMER_ASSIGN);
    }

    @Test
    void 주문_입금_상태에_주문_고객_선수금이_붙는다() {
        customerOrder(5L, 3L);
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(100000, 0));
        given(depositRepository.allocationsOfOrder(5L)).willReturn(List.of());
        given(depositRepository.prepaidOf(1L, 3L)).willReturn(250000L);

        assertThat(service.order(PARTNER, 1L, 5L).prepaidBalance()).isEqualTo(250000);
    }

    @Test
    void 거래_장부에_환불_줄이_더해지고_선수금이_붙는다() {
        ShopCustomer customer = mock(ShopCustomer.class);
        given(customerRepository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(customer));
        given(ledgerRepository.customerSales(1L, 3L)).willReturn(List.of());
        ShopDeposit d = ShopDeposit.restore(9L, 1L, 7L, 3L, TODAY.minusDays(1), DepositMethod.TRANSFER, 100000, null, null,
            10L, null, DepositStatus.ACTIVE, null, null, NOW, List.of(), List.of(
                new com.greenlink.shopcore.domain.deposit.model.DepositRefund(31L, 9L, TODAY, DepositMethod.TRANSFER, 30000,
                    "일부 환불", null, NOW, null, null),
                new com.greenlink.shopcore.domain.deposit.model.DepositRefund(32L, 9L, TODAY, DepositMethod.TRANSFER, 5000,
                    "취소된 환불", null, NOW, NOW, "잘못")));
        given(depositRepository.findByCustomer(1L, 3L)).willReturn(List.of(d));
        given(depositRepository.prepaidOf(1L, 3L)).willReturn(70000L);

        CustomerStatementView s = service.customerStatement(PARTNER, 1L, 3L);

        assertThat(s.lines()).extracting(CustomerStatementView.Line::type)
            .containsExactly(CustomerStatementView.LineType.DEPOSIT, CustomerStatementView.LineType.REFUND);
        assertThat(s.lines()).extracting(CustomerStatementView.Line::balance).containsExactly(-100000L, -70000L);
        assertThat(s.refundTotal()).isEqualTo(30000);
        assertThat(s.prepaidBalance()).isEqualTo(70000);
    }
}

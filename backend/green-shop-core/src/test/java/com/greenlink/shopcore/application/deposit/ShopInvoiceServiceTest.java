package com.greenlink.shopcore.application.deposit;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.application.deposit.service.ShopInvoiceService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.BrandBusinessInfoRepository;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.LedgerKind;
import com.greenlink.shopcore.domain.ledger.model.LedgerReason;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopInvoiceServiceTest {

    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);
    private static final YearMonth DEC = YearMonth.of(2026, 12);
    private static final LocalDateTime D5 = LocalDateTime.of(2026, 12, 5, 10, 0);

    @Mock ShopLedgerRepository ledgerRepository;
    @Mock ShopDepositRepository depositRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopBrandRepository brandRepository;
    @Mock BrandBusinessInfoRepository businessInfoRepository;
    @Mock BrandAccessUseCase brandAccess;

    ShopInvoiceService service;
    final List<LedgerEntry> entries = new ArrayList<>();
    final List<ShopOrder> orders = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new ShopInvoiceService(ledgerRepository, depositRepository, orderRepository, customerRepository,
            brandRepository, businessInfoRepository, brandAccess);
        ShopCustomer customer = mock(ShopCustomer.class);
        given(customer.getId()).willReturn(3L);
        given(customer.getName()).willReturn("한빛상사");
        given(customerRepository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(customer));
        given(brandRepository.findById(1L)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "샵", null)));
        given(businessInfoRepository.findByBrandId(1L)).willReturn(Optional.empty());
        given(ledgerRepository.customerSales(1L, 3L)).willReturn(entries);
        given(orderRepository.findAllByBrandIdAndIdIn(eq(1L), anyCollection())).willAnswer(inv -> {
            Collection<?> ids = inv.getArgument(1);
            return orders.stream().filter(o -> ids.contains(o.getId())).toList();
        });
        given(depositRepository.allocatedByOrder(any())).willReturn(Map.of());
    }

    private void sale(long orderId, long amount, LocalDateTime at) {
        entries.add(new LedgerEntry((long) entries.size() + 1, 1L, 7L, orderId, 3L, LedgerKind.SALE, amount,
            amount >= 0 ? LedgerReason.RECOGNIZED : LedgerReason.CANCELLED, at));
    }

    private void order(long id, long price, long adjustment) {
        ShopOrder o = ShopOrder.restore(id, 0L, "S-" + id, 1L, 7L, ShopOrderStatus.NOT_DISPATCHED,
            new ShopOrderDetails("한빛", "01012345678", "김상주", null, "주소", null, D5.plusDays(1), null, null,
                "장례식장" + id, "서울", "종로구", "FUNERAL", null), price + adjustment, null, D5,
            List.of(ShopOrderItem.restore(id * 10, null, null, null, null, "근조화환", "3단", 1, price, null, price, null)));
        orders.add(o.withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "직원", null, null, null, null, null,
            adjustment, adjustment == 0 ? null : "배송비", null), ShopCustomerOrderStatus.RECEIVED, null, null));
    }

    @Test
    void 선택_주문_명세_합계에서_입금을_빼면_주문별_미수_합과_같다_T024() {
        order(5L, 100000, 0);
        order(6L, 45000, 5000);
        sale(5L, 100000, D5);
        sale(6L, 50000, D5.plusDays(3));
        given(depositRepository.allocatedByOrder(any())).willReturn(Map.of(5L, 100000L, 6L, 20000L));

        InvoiceView v = service.invoice(PARTNER, 1L, 3L, DEC, Set.of());

        assertThat(v.orders()).extracting(InvoiceView.Order::orderNo).containsExactly("S-5", "S-6");
        assertThat(v.saleTotal()).isEqualTo(150000);
        assertThat(v.allocatedTotal()).isEqualTo(120000);
        assertThat(v.outstandingTotal()).isEqualTo(30000)
            .isEqualTo(v.orders().stream().mapToLong(InvoiceView.Order::outstanding).sum());
        InvoiceView.Order second = v.orders().get(1);
        assertThat(second.items()).singleElement().satisfies(i -> assertThat(i.spec()).isEqualTo("3단"));
        assertThat(second.adjustmentAmount()).isEqualTo(5000);
        assertThat(v.supplier().isEmpty()).isTrue();
        assertThat(v.brandName()).isEqualTo("샵");
    }

    @Test
    void 첫_매출이_11월인_주문은_12월에_수정돼도_12월_청구서에_없다() {
        order(5L, 100000, 0);
        order(6L, 50000, 0);
        sale(5L, 80000, LocalDateTime.of(2026, 11, 28, 9, 0));
        sale(5L, 20000, D5);   // 12월 수정 차액
        sale(6L, 50000, D5);

        assertThat(service.invoice(PARTNER, 1L, 3L, DEC, Set.of()).orders())
            .extracting(InvoiceView.Order::orderId).containsExactly(6L);
        InvoiceView nov = service.invoice(PARTNER, 1L, 3L, YearMonth.of(2026, 11), Set.of());
        assertThat(nov.orders()).singleElement().satisfies(o -> assertThat(o.sale()).isEqualTo(100000));
    }

    @Test
    void 취소로_매출이_0인_주문은_빠지고_orderIds_를_주면_그_주문만() {
        order(5L, 100000, 0);
        order(6L, 50000, 0);
        order(7L, 30000, 0);
        sale(5L, 100000, D5);
        sale(5L, -100000, D5.plusDays(1));
        sale(6L, 50000, D5);
        sale(7L, 30000, D5);

        assertThat(service.invoice(PARTNER, 1L, 3L, DEC, Set.of()).orders())
            .extracting(InvoiceView.Order::orderId).containsExactly(6L, 7L);
        InvoiceView only7 = service.invoice(PARTNER, 1L, 3L, DEC, Set.of(7L, 5L));
        assertThat(only7.orders()).extracting(InvoiceView.Order::orderId).containsExactly(7L);
        assertThat(only7.saleTotal()).isEqualTo(30000);
    }

    @Test
    void 주문이_없으면_빈_청구서_사업체_정보는_그대로() {
        given(businessInfoRepository.findByBrandId(1L)).willReturn(Optional.of(
            BrandBusinessInfo.of(1L, "꽃집", "김대표", "1234567890", null, null, null, null, null, null)));

        InvoiceView v = service.invoice(PARTNER, 1L, 3L, DEC, Set.of());

        assertThat(v.orders()).isEmpty();
        assertThat(v.saleTotal()).isZero();
        assertThat(v.supplier().businessName()).isEqualTo("꽃집");
        verify(orderRepository, never()).findAllByBrandIdAndIdIn(any(), any());
    }

    @Test
    void 다른_브랜드_고객_권한_없음_월_없음은_거부() {
        given(customerRepository.findByIdAndBrandId(4L, 1L)).willReturn(Optional.empty());
        assertCode(() -> service.invoice(PARTNER, 1L, 4L, DEC, Set.of()), ShopErrorCode.CUSTOMER_NOT_FOUND);
        assertCode(() -> service.invoice(PARTNER, 1L, 3L, null, Set.of()), ShopErrorCode.INVOICE_MONTH_INVALID);

        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND))
            .given(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 2L);
        assertCode(() -> service.invoice(PARTNER, 2L, 3L, DEC, Set.of()), ShopErrorCode.BRAND_NOT_FOUND);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOf(ShopBusinessException.class)
            .satisfies(e -> assertThat(((ShopBusinessException) e).getErrorCode()).isEqualTo(code));
    }
}

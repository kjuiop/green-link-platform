package com.greenlink.shopcore.application.document;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.document.dto.OrderDocumentView;
import com.greenlink.shopcore.application.document.service.ShopOrderDocumentService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.BrandBusinessInfoRepository;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.deposit.model.DepositMethod;
import com.greenlink.shopcore.domain.deposit.model.OrderAllocation;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** 거래명세표·간이영수증(#1129) — 장부 매출, 확인된 입금만, 막는 경우 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderDocumentServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 15, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);
    private static final BrandBusinessInfo SUPPLIER = BrandBusinessInfo.of(1L, "한빛꽃집", "김대표", "1234567890",
        "서울 종로구", "0212345678", null, null, null, NOW);

    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopOrderRepository orderRepository;
    @Mock ShopBrandRepository brandRepository;
    @Mock BrandBusinessInfoRepository businessInfoRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopLedgerRepository ledgerRepository;
    @Mock ShopDepositRepository depositRepository;
    ShopOrderDocumentService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderDocumentService(brandAccess, orderRepository, brandRepository, businessInfoRepository,
            customerRepository, ledgerRepository, depositRepository, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order(null, ShopCustomerOrderStatus.RECEIVED)));
        given(brandRepository.findById(1L)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "샵", null)));
        given(businessInfoRepository.findByBrandId(1L)).willReturn(Optional.of(SUPPLIER));
        given(ledgerRepository.totalsOf(5L)).willReturn(new OrderLedger.Totals(75000, 50000));
        given(depositRepository.allocationsOfOrder(5L)).willReturn(List.of());
    }

    private static ShopOrder order(Long customerId, ShopCustomerOrderStatus status) {
        ShopOrder o = ShopOrder.restore(5L, 0L, "S-5", 1L, 7L, ShopOrderStatus.NOT_DISPATCHED,
            new ShopOrderDetails("한빛건설", "0255551234", "김상주", null, "주소", null, NOW.plusDays(1), null, null,
                "서울장례식장", "서울", "종로구", "FUNERAL", null), 75000L, null, NOW,
            List.of(ShopOrderItem.direct("근조화환", "3단", 1, 70000)))
            .withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "직원", null, null, null, null, null,
                5000, "배송비", null), status, null, null);
        return customerId == null ? o : o.withCustomer(customerId);
    }

    private static OrderAllocation alloc(long id, LocalDate on, DepositMethod method, long amount, boolean active) {
        return new OrderAllocation(id, id, on, method, "입금자", amount, NOW, active);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 거래명세표는_상품_조정과_장부_매출을_싣고_고객이_없으면_주문자로_표시한다() {
        OrderDocumentView v = service.statement(PARTNER, 1L, 5L);

        assertThat(v.supplier().businessName()).isEqualTo("한빛꽃집");
        assertThat(v.buyer().customerId()).isNull();
        assertThat(v.buyer().name()).isEqualTo("한빛건설");
        assertThat(v.items()).singleElement().satisfies(i -> {
            assertThat(i.name()).isEqualTo("근조화환");
            assertThat(i.lineAmount()).isEqualTo(70000);
        });
        assertThat(v.adjustmentAmount()).isEqualTo(5000);
        assertThat(v.saleTotal()).isEqualTo(75000);
        assertThat(v.payments()).isEmpty();
        assertThat(v.issuedOn()).isEqualTo(NOW.toLocalDate());
        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
    }

    @Test
    void 고객이_연결된_주문은_고객_이름으로_표시한다() {
        given(orderRepository.findByIdAndBrandId(5L, 1L))
            .willReturn(Optional.of(order(3L, ShopCustomerOrderStatus.RECEIVED)));
        ShopCustomer c = mock(ShopCustomer.class);
        given(c.getId()).willReturn(3L);
        given(c.getName()).willReturn("한빛상사");
        given(customerRepository.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(c));

        assertThat(service.statement(PARTNER, 1L, 5L).buyer().name()).isEqualTo("한빛상사");
    }

    @Test
    void 간이영수증은_확인된_입금만_더한다() {
        given(depositRepository.allocationsOfOrder(5L)).willReturn(List.of(
            alloc(2L, LocalDate.of(2026, 12, 10), DepositMethod.CASH, 20000, true),
            alloc(1L, LocalDate.of(2026, 12, 9), DepositMethod.TRANSFER, 30000, true),
            alloc(3L, LocalDate.of(2026, 12, 11), DepositMethod.CARD, 25000, false)));

        OrderDocumentView v = service.simpleReceipt(PARTNER, 1L, 5L);

        assertThat(v.paidTotal()).isEqualTo(50000);
        assertThat(v.payments()).extracting(OrderDocumentView.Payment::method)
            .containsExactly(DepositMethod.TRANSFER, DepositMethod.CASH);
    }

    @Test
    void 확인된_입금이_없으면_간이영수증을_낼_수_없다() {
        given(depositRepository.allocationsOfOrder(5L)).willReturn(List.of(
            alloc(3L, LocalDate.of(2026, 12, 11), DepositMethod.CARD, 25000, false)));

        assertCode(() -> service.simpleReceipt(PARTNER, 1L, 5L), ShopErrorCode.DOCUMENT_NO_CONFIRMED_DEPOSIT);
    }

    @Test
    void 사업체_정보가_없으면_두_문서_모두_막는다() {
        given(businessInfoRepository.findByBrandId(1L)).willReturn(Optional.of(BrandBusinessInfo.empty(1L)));
        assertCode(() -> service.statement(PARTNER, 1L, 5L), ShopErrorCode.DOCUMENT_SUPPLIER_MISSING);

        given(businessInfoRepository.findByBrandId(1L)).willReturn(Optional.empty());
        assertCode(() -> service.simpleReceipt(PARTNER, 1L, 5L), ShopErrorCode.DOCUMENT_SUPPLIER_MISSING);
    }

    @Test
    void 취소된_주문은_증빙을_낼_수_없다() {
        given(orderRepository.findByIdAndBrandId(5L, 1L))
            .willReturn(Optional.of(order(null, ShopCustomerOrderStatus.CANCELLED)));

        assertCode(() -> service.statement(PARTNER, 1L, 5L), ShopErrorCode.DOCUMENT_ORDER_CANCELLED);
    }

    @Test
    void 다른_브랜드_주문은_찾을_수_없고_권한이_없으면_막는다() {
        assertCode(() -> service.statement(PARTNER, 2L, 5L), ShopErrorCode.ORDER_MANAGE_NOT_FOUND);

        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
        assertCode(() -> service.statement(PARTNER, 1L, 5L), ShopErrorCode.BRAND_ACCESS_DENIED);
    }
}

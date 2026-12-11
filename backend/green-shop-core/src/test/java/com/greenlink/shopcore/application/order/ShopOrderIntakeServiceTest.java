package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.service.ShopCustomerRegistry;
import com.greenlink.shopcore.application.order.dto.DuplicateCandidate;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.application.order.exception.DuplicateOrderSuspectedException;
import com.greenlink.shopcore.application.order.service.OrderNoGenerator;
import com.greenlink.shopcore.application.order.service.ShopOrderIntakeService;
import com.greenlink.shopcore.application.order.service.ShopOrderIntakeWriter;
import com.greenlink.shopcore.application.order.usecase.ShopOrderIntakeUseCase;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderIntakeServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopBrandRepository brandRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock IdentityVerifier identityVerifier;
    @Mock BrandSaleSettingRepository saleSettingRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopCustomerRegistry customerRegistry;
    @Mock OrderNoGenerator orderNoGenerator;
    @Mock AuditRecorder audit;
    @Mock com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository ownProductRepository;
    ShopOrderIntakeService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        ShopOrderIntakeWriter writer = new ShopOrderIntakeWriter(orderRepository, saleSettingRepository,
            customerRepository, customerRegistry, orderNoGenerator, audit, ownProductRepository, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class));
        service = new ShopOrderIntakeService(brandAccess, brandRepository, orderRepository, identityVerifier, writer, clock);
    }

    private void readyToSave() {
        given(brandRepository.findById(1L)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", null)));
        // 거절 케이스는 주문번호·저장까지 가지 않는다
        org.mockito.Mockito.lenient().when(orderNoGenerator.next(any())).thenReturn("S-20261209-AAA111");
        org.mockito.Mockito.lenient().when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        given(identityVerifier.getAccounts(List.of(10L)))
            .willReturn(List.of(new AccountProfile(10L, "staff", "김직원", "회사", false, true, true)));
    }

    private static ReceiveOrderCommand command(Long customerId, String phone, List<ReceiveOrderCommand.Line> lines) {
        return new ReceiveOrderCommand(OrderChannel.PHONE, customerId, "한빛건설", phone, "FUNERAL", null,
            NOW.plusHours(4), "서울성모병원 장례식장", null, "3호실", "서울", "서초구", "김현우", null,
            "한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", null, null, "배송 전 연락", "월말 청구",
            PaymentTerms.MONTHLY, 0, null, lines, false);
    }

    private static List<ReceiveOrderCommand.Line> directLine() {
        return List.of(new ReceiveOrderCommand.Line(null, "근조 바구니", "대", 1, 70000L));
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 접수하면_담당자_이름과_고유키를_남기고_감사_로그를_같이_쓴다() {
        readyToSave();
        BrandSaleSetting s = BrandSaleSetting.of(3L, 1L, 103L, 4L, 100000L, false, "가게", "근조 3단", null, 0, null,
            50000, true, false, true, true, NOW);
        given(saleSettingRepository.findAllByIdInAndBrandId(List.of(3L), 1L)).willReturn(List.of(s));

        ShopOrderIntakeUseCase.Result r = service.receive(PARTNER, 1L, command(null, "02-555-1234",
            List.of(new ReceiveOrderCommand.Line(3L, null, null, 1, null), directLine().get(0))), " key-1 ");

        assertThat(r.created()).isTrue();
        ShopOrder o = r.order();
        assertThat(o.getTotalAmount()).isEqualTo(170000L);
        assertThat(o.getIntake().receivedByAdminId()).isEqualTo(10L);
        assertThat(o.getIntake().receivedByName()).isEqualTo("김직원");
        assertThat(o.getIntake().idempotencyKey()).isEqualTo("key-1");
        assertThat(o.getCompanyId()).isEqualTo(7L);
        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ORDER_CREATE);
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 · PHONE · 한빛건설 · 170,000원");
        // 유선번호면 고객을 자동으로 만들지 않는다
        verify(customerRegistry, never()).recordOrder(anyLong(), anyLong(), anyString(), anyString(), any());
    }

    @Test
    void 유선번호도_직원이_등록해_둔_같은_번호_고객이_있으면_연결하고_최근_주문만_갱신한다() {
        readyToSave();
        ShopCustomer registered = ShopCustomer.restore(77L, 1L, 7L, "025551234", "한빛건설(주)",
            com.greenlink.shopcore.domain.customer.model.ShopCustomerType.GUEST, null, null, null, null, NOW, null);
        given(customerRepository.findByBrandIdAndPhone(1L, "025551234")).willReturn(Optional.of(registered));
        given(customerRepository.save(registered)).willReturn(registered);

        ShopOrder o = service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), null).order();

        assertThat(o.getCustomerId()).isEqualTo(77L);
        assertThat(registered.getLastOrderAt()).isEqualTo(NOW);
        verify(customerRegistry, never()).recordOrder(anyLong(), anyLong(), anyString(), anyString(), any());
    }

    @Test
    void 유선번호인데_등록된_고객이_없으면_고객_없이_접수한다() {
        readyToSave();
        given(customerRepository.findByBrandIdAndPhone(1L, "025551234")).willReturn(Optional.empty());

        ShopOrder o = service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), null).order();

        assertThat(o.getCustomerId()).isNull();
        verify(customerRepository, never()).save(any());
    }

    @Test
    void 휴대폰이면_고객을_찾거나_비회원으로_만들어_연결한다() {
        readyToSave();
        given(customerRegistry.recordOrder(1L, 7L, "01012345678", "한빛건설", NOW)).willReturn(55L);

        ShopOrder o = service.receive(PARTNER, 1L, command(null, "010-1234-5678", directLine()), null).order();

        assertThat(o.getCustomerId()).isEqualTo(55L);
    }

    @Test
    void 고른_고객은_같은_브랜드여야_하고_최근_주문만_갱신한다() {
        readyToSave();
        ShopCustomer c = ShopCustomer.restore(55L, 1L, 7L, "01099998888", "단골", null, null, null, null, null, NOW, null);
        given(customerRepository.findByIdAndBrandId(55L, 1L)).willReturn(Optional.of(c));
        given(customerRepository.save(c)).willReturn(c);

        ShopOrder o = service.receive(PARTNER, 1L, command(55L, "02-555-1234", directLine()), null).order();

        assertThat(o.getCustomerId()).isEqualTo(55L);
        assertThat(c.getName()).isEqualTo("단골");
    }

    @Test
    void 다른_브랜드_고객은_거절한다() {
        readyToSave();
        given(customerRepository.findByIdAndBrandId(99L, 1L)).willReturn(Optional.empty());
        assertCode(() -> service.receive(PARTNER, 1L, command(99L, "02-555-1234", directLine()), null),
            ShopErrorCode.CUSTOMER_NOT_FOUND);
        verify(orderRepository, never()).save(any());
    }

    private static com.greenlink.shopcore.domain.ownproduct.model.OwnProduct own(long id, boolean active) {
        return com.greenlink.shopcore.domain.ownproduct.model.OwnProduct.restore(id, 1L, "W-0" + id, "자체 근조 3단",
            com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH, "특대", 120000L, 80000L,
            null, active, NOW.minusDays(3), NOW.minusDays(1), null);
    }

    @Test
    void 자체_상품_줄은_이름_규격을_스냅샷하고_단가가_없으면_지금_판매가() {
        readyToSave();
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L, 10L), 1L))
            .willReturn(List.of(own(9L, true), own(10L, true)));

        ShopOrder o = service.receive(PARTNER, 1L, command(null, "02-555-1234", List.of(
            new ReceiveOrderCommand.Line(null, "무시되는 이름", null, 2, null, 9L),
            new ReceiveOrderCommand.Line(null, null, null, 1, 100000L, 10L))), null).order();

        assertThat(o.getItems()).extracting(ShopOrderItem::getOwnProductId, ShopOrderItem::getName,
                ShopOrderItem::getSpec, ShopOrderItem::getUnitPrice, ShopOrderItem::getLineAmount)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(9L, "자체 근조 3단", "특대", 120000L, 240000L),
                org.assertj.core.groups.Tuple.tuple(10L, "자체 근조 3단", "특대", 100000L, 100000L));
        assertThat(o.getItems()).allSatisfy(i -> {
            assertThat(i.isDirect()).isTrue();
            assertThat(i.getSaleSettingId()).isNull();
            assertThat(i.getOnurimProductId()).isNull();
        });
        assertThat(o.getTotalAmount()).isEqualTo(340000L);
    }

    @Test
    void 다른_브랜드_자체_상품은_거절한다() {
        readyToSave();
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of());
        assertCode(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234",
            List.of(new ReceiveOrderCommand.Line(null, null, null, 1, null, 9L))), null), ShopErrorCode.OWN_PRODUCT_NOT_FOUND);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 사용_중지된_자체_상품은_새로_접수할_수_없다() {
        readyToSave();
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of(own(9L, false)));
        assertCode(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234",
            List.of(new ReceiveOrderCommand.Line(null, null, null, 1, null, 9L))), null), ShopErrorCode.OWN_PRODUCT_INACTIVE);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 같은_자체_상품을_두_줄로_넣거나_판매_설정과_함께_보내면_거절한다() {
        readyToSave();
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of(own(9L, true)));
        assertCode(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234", List.of(
                new ReceiveOrderCommand.Line(null, null, null, 1, null, 9L),
                new ReceiveOrderCommand.Line(null, null, null, 1, 90000L, 9L))), null),
            ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234",
                List.of(new ReceiveOrderCommand.Line(3L, null, null, 1, null, 9L))), null),
            ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 다른_브랜드_판매_설정은_거절한다() {
        readyToSave();
        given(saleSettingRepository.findAllByIdInAndBrandId(List.of(8L), 1L)).willReturn(List.of());
        assertCode(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234",
            List.of(new ReceiveOrderCommand.Line(8L, null, null, 1, null))), null), ShopErrorCode.SALE_SETTING_NOT_FOUND);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 직접_입력_상품에_단가가_없으면_거절한다() {
        readyToSave();
        assertCode(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234",
            List.of(new ReceiveOrderCommand.Line(null, "꽃", null, 1, null))), null), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
    }

    @Test
    void 브랜드_접근_권한이_없으면_아무것도_하지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 2L);
        assertCode(() -> service.receive(PARTNER, 2L, command(null, "02-555-1234", directLine()), "k"),
            ShopErrorCode.BRAND_ACCESS_DENIED);
        verify(orderRepository, never()).findByBrandIdAndIdempotencyKey(any(), any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 같은_고유키로_다시_오면_새로_만들지_않고_처음_주문을_돌려준다() {
        ShopOrder existing = org.mockito.Mockito.mock(ShopOrder.class);
        given(orderRepository.findByBrandIdAndIdempotencyKey(1L, "key-1")).willReturn(Optional.of(existing));

        ShopOrderIntakeUseCase.Result r = service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), "key-1");

        assertThat(r.created()).isFalse();
        assertThat(r.order()).isSameAs(existing);
        // 재시도는 비슷한 주문 판정 전에 돌려준다(자기 자신과 비슷하다고 걸리지 않게)
        verify(orderRepository, never()).findSameDayForDuplicate(any(), any(), any(), org.mockito.ArgumentMatchers.anyInt());
        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 같은_고유키가_동시에_와서_저장이_충돌하면_먼저_저장된_주문을_돌려준다() {
        readyToSave();
        ShopOrder winner = org.mockito.Mockito.mock(ShopOrder.class);
        given(orderRepository.findByBrandIdAndIdempotencyKey(1L, "key-1"))
            .willReturn(Optional.empty()).willReturn(Optional.of(winner));
        given(orderRepository.save(any())).willThrow(new DataIntegrityViolationException("uk"));

        ShopOrderIntakeUseCase.Result r = service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), "key-1");

        assertThat(r.created()).isFalse();
        assertThat(r.order()).isSameAs(winner);
    }

    /** command() 와 같은 사람·장소·상품·리본의 기존 주문 */
    private static ShopOrder existingOrder(String ordererPhone, String receiverName) {
        ShopOrderDetails d = new ShopOrderDetails("다른거래처", ordererPhone, receiverName, null, "", "특실",
            NOW.plusHours(2), null, "삼가 고인의 명복을 빕니다", "서울성모병원 장례식장", "서울", "서초구", "FUNERAL", null);
        return ShopOrder.restore(21L, 0L, "S-20261209-OLD001", 1L, 7L, ShopOrderStatus.NOT_DISPATCHED, d, 70000L, null,
            NOW, List.of(ShopOrderItem.direct("근조 바구니", "대", 1, 70000L)));
    }

    private void sameDay(ShopOrder... orders) {
        LocalDateTime day = NOW.toLocalDate().atStartOfDay();
        given(orderRepository.findSameDayForDuplicate(1L, day, day.plusDays(1), 300)).willReturn(List.of(orders));
    }

    @Test
    void 비슷한_주문이_있으면_저장하지_않고_후보와_일치_항목을_돌려준다() {
        readyToSave();
        sameDay(existingOrder("02-555-1234", "김현우"));

        assertThatThrownBy(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), "k"))
            .isInstanceOfSatisfying(DuplicateOrderSuspectedException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_INTAKE_DUPLICATE_SUSPECTED);
                assertThat(e.getCandidates()).hasSize(1);
                DuplicateCandidate c = e.getCandidates().get(0);
                assertThat(c.orderNo()).isEqualTo("S-20261209-OLD001");
                assertThat(c.matched()).containsExactly("RECIPIENT", "ORDERER_PHONE", "PLACE", "PRODUCT", "RIBBON");
                assertThat(c.itemSummary()).isEqualTo("근조 바구니");
            });
        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 비슷한_주문을_확인하고_계속하면_저장하고_감사_로그에_남긴다() {
        readyToSave();
        sameDay(existingOrder("010-9999-0000", "김 현우"));
        ReceiveOrderCommand base = command(null, "02-555-1234", directLine());
        ReceiveOrderCommand acknowledged = new ReceiveOrderCommand(base.channel(), base.customerId(), base.ordererName(),
            base.ordererPhone(), base.eventKind(), base.eventAt(), base.deliveryAt(), base.placeName(),
            base.deliveryAddress(), base.deliveryAddressDetail(), base.sido(), base.sigungu(), base.receiverName(),
            base.receiverPhone(), base.ribbonLeft(), base.ribbonRight(), base.cardMessage(), base.memo(),
            base.vendorMemo(), base.internalMemo(), base.paymentTerms(), base.adjustmentAmount(),
            base.adjustmentReason(), base.items(), true);

        ShopOrderIntakeUseCase.Result r = service.receive(PARTNER, 1L, acknowledged, "k");

        assertThat(r.created()).isTrue();
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).endsWith(" · 비슷한 주문 S-20261209-OLD001 확인 후 접수");
    }

    @Test
    void 장소_상품_리본만_같고_사람이_다르면_그냥_저장한다() {
        readyToSave();
        sameDay(existingOrder("010-9999-0000", "박상주"));

        ShopOrderIntakeUseCase.Result r = service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), "k");

        assertThat(r.created()).isTrue();
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).doesNotContain("비슷한 주문");
    }

    @Test
    void 고유키가_너무_길면_거절한다() {
        assertCode(() -> service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), "k".repeat(65)),
            ShopErrorCode.ORDER_INTAKE_INVALID);
    }

    @Test
    void 담당자_이름_조회가_실패해도_접수한다() {
        given(brandRepository.findById(1L)).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", null)));
        given(orderNoGenerator.next(any())).willReturn("S-20261209-AAA111");
        given(orderRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(identityVerifier.getAccounts(eq(List.of(10L)))).willThrow(new IllegalStateException("onurim down"));

        ShopOrder o = service.receive(PARTNER, 1L, command(null, "02-555-1234", directLine()), null).order();

        assertThat(o.getIntake().receivedByName()).isNull();
        assertThat(o.getIntake().receivedByAdminId()).isEqualTo(10L);
    }
}

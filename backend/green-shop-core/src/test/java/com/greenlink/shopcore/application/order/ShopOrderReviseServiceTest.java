package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customer.service.ShopCustomerRegistry;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.application.order.service.ShopOrderReviseService;
import com.greenlink.shopcore.application.order.service.ShopOrderReviseWriter;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ShopOrderReviseServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);
    private static final ManagementActor ACTOR = new ManagementActor(10L, 7L, ShopRole.BRAND_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopOrderRepository orderRepository;
    @Mock ShopBrandRepository brandRepository;
    @Mock BrandSaleSettingRepository saleSettingRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopCustomerRegistry customerRegistry;
    @Mock AuditRecorder audit;
    @Mock com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository ownProductRepository;
    ShopOrderReviseService service;

    @BeforeEach
    void setUp() {
        ShopOrderReviseWriter writer = new ShopOrderReviseWriter(orderRepository, saleSettingRepository,
            customerRepository, audit, ownProductRepository, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class));
        service = new ShopOrderReviseService(brandAccess, writer, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
    }

    /** 저장된 직원 접수 주문(version 3, 고객 40) */
    private static ShopOrder saved() {
        return saved(List.of(ShopOrderItem.direct("근조 바구니", "대", 1, 70000L)));
    }

    private static ShopOrder saved(List<ShopOrderItem> items) {
        ShopOrderDetails d = new ShopOrderDetails("한빛건설", "025551234", "김현우", null, null, "3호실",
            NOW.plusHours(4), "한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", "서울성모병원 장례식장", "서울", "서초구",
            "FUNERAL", "배송 전 연락");
        return ShopOrder.restore(5L, 3L, "S-20261209-AAA111", 1L, 7L, ShopOrderStatus.NOT_DISPATCHED, d, 70000L, null,
                NOW.minusHours(1), items)
            .withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, null, null, "월말 청구",
                PaymentTerms.MONTHLY, 0, null, "key-1"), null, NOW.minusHours(1), "김직원")
            .withCustomer(40L);
    }

    private static ReceiveOrderCommand command(String phone, String ribbonRight, long price) {
        // 화면은 연결된 고객(40)을 그대로 보낸다
        return new ReceiveOrderCommand(OrderChannel.PHONE, 40L, "한빛건설", phone, "FUNERAL", null,
            NOW.plusHours(4), "서울성모병원 장례식장", null, "3호실", "서울", "서초구", "김현우", null,
            "한빛건설 임직원 일동", ribbonRight, null, "배송 전 연락", null, "월말 청구",
            PaymentTerms.MONTHLY, 0, null, List.of(new ReceiveOrderCommand.Line(null, "근조 바구니", "대", 1, price)), false);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 바뀐_항목을_감사_로그에_남기고_저장한다() {
        ShopOrder o = saved();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L, command("02-555-1234", "근조", 80000), 3L);

        assertThat(r.getTotalAmount()).isEqualTo(80000);
        assertThat(r.isRevised()).isTrue();
        assertThat(r.getCustomerId()).isEqualTo(40L);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ORDER_UPDATE);
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 수정: 리본 오른쪽, 상품, 합계 70,000원→80,000원");
        verifyNoInteractions(customerRegistry);
    }

    private static com.greenlink.shopcore.domain.ownproduct.model.OwnProduct own(long id, boolean active, long price) {
        return com.greenlink.shopcore.domain.ownproduct.model.OwnProduct.restore(id, 1L, null, "자체 근조 " + id,
            com.greenlink.shopcore.domain.ownproduct.model.OwnProductCategory.FUNERAL_WREATH, "특대", price, null, null,
            active, NOW.minusDays(3), NOW.minusDays(1), null);
    }

    private static ReceiveOrderCommand withLines(ReceiveOrderCommand c, List<ReceiveOrderCommand.Line> lines) {
        return new ReceiveOrderCommand(c.channel(), c.customerId(), c.ordererName(), c.ordererPhone(), c.eventKind(),
            c.eventAt(), c.deliveryAt(), c.placeName(), c.deliveryAddress(), c.deliveryAddressDetail(), c.sido(),
            c.sigungu(), c.receiverName(), c.receiverPhone(), c.ribbonLeft(), c.ribbonRight(), c.cardMessage(), c.memo(),
            c.vendorMemo(), c.internalMemo(), c.paymentTerms(), c.adjustmentAmount(), c.adjustmentReason(), lines,
            c.duplicateAcknowledged());
    }

    @Test
    void 이미_주문에_있던_자체_상품은_그_사이_중지돼도_그대로_수정할_수_있다() {
        // 접수 때 값(이름·단가 70,000) 스냅샷, 지금은 중지 + 판매가 90,000
        ShopOrderItem kept = ShopOrderItem.restore(1L, null, null, null, null, "자체 근조 9", "특대", 1, 70000L, null,
            70000L, 9L);
        ShopOrder o = saved(List.of(kept));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of(own(9L, false, 90000L)));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "근조", 70000),
            List.of(new ReceiveOrderCommand.Line(null, null, null, 2, 70000L, 9L))), 3L);

        assertThat(r.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getOwnProductId()).isEqualTo(9L);
            assertThat(i.getQuantity()).isEqualTo(2);
            assertThat(i.getUnitPrice()).isEqualTo(70000L);
        });
        assertThat(r.getTotalAmount()).isEqualTo(140000L);
    }

    @Test
    void 자체_상품_이름이_바뀐_뒤_리본만_고쳐도_줄은_접수_때_값_그대로다() {
        // 접수 때 "근조 바구니 / 대 / 70,000", 지금 상품은 "자체 근조 9 / 특대 / 90,000"
        ShopOrderItem kept = ShopOrderItem.restore(1L, null, null, null, null, "근조 바구니", "대", 1, 70000L, null,
            70000L, 9L);
        ShopOrder o = saved(List.of(kept));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of(own(9L, true, 90000L)));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "근조", 70000),
            List.of(new ReceiveOrderCommand.Line(null, null, null, 1, 70000L, 9L))), 3L);

        assertThat(r.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getName()).isEqualTo("근조 바구니");
            assertThat(i.getSpec()).isEqualTo("대");
            assertThat(i.getOwnProductId()).isEqualTo(9L);
        });
        // 리본만 바뀌었으면 "상품" 변경이 없다
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 수정: 리본 오른쪽");
    }

    @Test
    void 이름이_바뀐_자체_상품만_있고_아무것도_안_고치면_저장하지_않는다() {
        ShopOrderItem kept = ShopOrderItem.restore(1L, null, null, null, null, "근조 바구니", "대", 1, 70000L, null,
            70000L, 9L);
        ShopOrder o = saved(List.of(kept));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of(own(9L, true, 90000L)));

        service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "삼가 고인의 명복을 빕니다", 70000),
            List.of(new ReceiveOrderCommand.Line(null, null, null, 1, 70000L, 9L))), 3L);

        verify(orderRepository, never()).save(any());
        verifyNoInteractions(audit);
    }

    @Test
    void 기존_줄_수량을_바꾸면_이름은_그대로_두고_상품과_합계가_바뀐다() {
        ShopOrderItem kept = ShopOrderItem.restore(1L, null, null, null, null, "근조 바구니", "대", 1, 70000L, null,
            70000L, 9L);
        ShopOrder o = saved(List.of(kept));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of(own(9L, true, 90000L)));
        given(orderRepository.save(o)).willReturn(o);

        // 단가를 비우면 지금 판매가(90,000)가 아니라 기존 줄 단가(70,000)
        ShopOrder r = service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "삼가 고인의 명복을 빕니다", 70000),
            List.of(new ReceiveOrderCommand.Line(null, null, null, 2, null, 9L))), 3L);

        assertThat(r.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getName()).isEqualTo("근조 바구니");
            assertThat(i.getQuantity()).isEqualTo(2);
            assertThat(i.getUnitPrice()).isEqualTo(70000L);
        });
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 수정: 상품, 합계 70,000원→140,000원");
    }

    @Test
    void 새로_넣은_자체_상품_줄은_지금_상품_값으로_남긴다() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(saved()));
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L), 1L)).willReturn(List.of(own(9L, true, 90000L)));
        given(orderRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        ShopOrder r = service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "삼가 고인의 명복을 빕니다", 70000),
            List.of(new ReceiveOrderCommand.Line(null, null, null, 1, null, 9L))), 3L);

        assertThat(r.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getName()).isEqualTo("자체 근조 9");
            assertThat(i.getSpec()).isEqualTo("특대");
            assertThat(i.getUnitPrice()).isEqualTo(90000L);
        });
    }

    @Test
    void 판매_설정_이름_수주사가_바뀌어도_기존_줄은_접수_때_값_그대로다() {
        ShopOrderItem kept = ShopOrderItem.restore(1L, 3L, 100L, 200L, "꽃집A", "근조 3단", null, 1, 70000L, 50000L,
            70000L, null);
        ShopOrder o = saved(List.of(kept));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(saleSettingRepository.findAllByIdInAndBrandId(List.of(3L), 1L)).willReturn(List.of(
            com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting.of(3L, 1L, 100L, 300L, 80000L, true,
                "꽃집B", "근조 3단(신)", "FUNERAL", 0, null, 60000L, true, false, true, true, NOW.minusDays(1))));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "근조", 70000),
            List.of(new ReceiveOrderCommand.Line(3L, null, null, 1, 70000L))), 3L);

        assertThat(r.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getName()).isEqualTo("근조 3단");
            assertThat(i.getVendorCompanyId()).isEqualTo(200L);
            assertThat(i.getVendorName()).isEqualTo("꽃집A");
            assertThat(i.getOnurimPrice()).isEqualTo(50000L);
            assertThat(i.getUnitPrice()).isEqualTo(70000L);
        });
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 수정: 리본 오른쪽");
    }

    @Test
    void 기존_판매_설정이_다른_브랜드로_빠졌으면_수정도_거부한다() {
        ShopOrderItem kept = ShopOrderItem.restore(1L, 3L, 100L, 200L, "꽃집A", "근조 3단", null, 1, 70000L, 50000L,
            70000L, null);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(saved(List.of(kept))));
        given(saleSettingRepository.findAllByIdInAndBrandId(List.of(3L), 1L)).willReturn(List.of());

        assertCode(() -> service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "근조", 70000),
            List.of(new ReceiveOrderCommand.Line(3L, null, null, 1, 70000L))), 3L), ShopErrorCode.SALE_SETTING_NOT_FOUND);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 수정에서도_중지된_자체_상품을_새_줄로_넣을_수는_없다() {
        ShopOrderItem kept = ShopOrderItem.restore(1L, null, null, null, null, "자체 근조 9", "특대", 1, 70000L, null,
            70000L, 9L);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(saved(List.of(kept))));
        given(ownProductRepository.findAllByIdInAndBrandId(List.of(9L, 10L), 1L))
            .willReturn(List.of(own(9L, false, 70000L), own(10L, false, 50000L)));

        assertCode(() -> service.revise(ACTOR, 1L, 5L, withLines(command("02-555-1234", "근조", 70000), List.of(
                new ReceiveOrderCommand.Line(null, null, null, 1, 70000L, 9L),
                new ReceiveOrderCommand.Line(null, null, null, 1, null, 10L))), 3L),
            ShopErrorCode.OWN_PRODUCT_INACTIVE);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 자체_상품을_직접_입력으로_바꾸면_상품이_바뀐_것이다() {
        ShopOrderItem kept = ShopOrderItem.restore(1L, null, null, null, null, "근조 바구니", "대", 1, 70000L, null,
            70000L, 9L);
        ShopOrder o = saved(List.of(kept));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        // 이름·규격·단가가 같아도 자체 상품 연결이 끊기면 상품 변경
        service.revise(ACTOR, 1L, 5L, command("02-555-1234", "삼가 고인의 명복을 빕니다", 70000), 3L);

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 수정: 상품");
    }

    @Test
    void 화면이_본_버전과_다르면_다른_관리자가_먼저_고친_것이다() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(saved()));
        assertCode(() -> service.revise(ACTOR, 1L, 5L, command("02-555-1234", "근조", 80000), 2L),
            ShopErrorCode.ORDER_REVISE_CONFLICT);
        assertCode(() -> service.revise(ACTOR, 1L, 5L, command("02-555-1234", "근조", 80000), null),
            ShopErrorCode.ORDER_REVISE_CONFLICT);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 저장_순간_동시_충돌도_같은_안내로_바꾼다() {
        ShopOrder o = saved();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willThrow(new OptimisticLockingFailureException("version"));
        assertCode(() -> service.revise(ACTOR, 1L, 5L, command("02-555-1234", "근조", 80000), 3L),
            ShopErrorCode.ORDER_REVISE_CONFLICT);
    }

    @Test
    void 아무것도_안_바뀌면_저장도_로그도_없다() {
        ShopOrder o = saved();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        service.revise(ACTOR, 1L, 5L, command("02-555-1234", "삼가 고인의 명복을 빕니다", 70000), 3L);
        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    private static ReceiveOrderCommand withCustomer(ReceiveOrderCommand c, Long customerId) {
        return new ReceiveOrderCommand(c.channel(), customerId, c.ordererName(), c.ordererPhone(), c.eventKind(),
            c.eventAt(), c.deliveryAt(), c.placeName(), c.deliveryAddress(), c.deliveryAddressDetail(), c.sido(),
            c.sigungu(), c.receiverName(), c.receiverPhone(), c.ribbonLeft(), c.ribbonRight(), c.cardMessage(), c.memo(),
            c.vendorMemo(), c.internalMemo(), c.paymentTerms(), c.adjustmentAmount(), c.adjustmentReason(), c.items(),
            c.duplicateAcknowledged());
    }

    @Test
    void 고객을_그대로_두고_주문자_번호만_바꾸면_고객_연결을_유지한다() {
        // 회사 공용 계정: 다른 직원 번호로 주문자를 바꿔도 같은 회사 고객 주문이다(#1142, #1144)
        ShopOrder o = saved();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L, command("010-2222-3333", "삼가 고인의 명복을 빕니다", 70000), 3L);

        assertThat(r.getCustomerId()).isEqualTo(40L);
        assertThat(r.getDetails().ordererPhone()).isEqualTo("01022223333");
        verifyNoInteractions(customerRegistry);
        verify(customerRepository, never()).findByBrandIdAndPhone(anyLong(), anyString());
    }

    @Test
    void 연결_해제하면_번호와_상관없이_고객_없음으로_저장하고_감사_로그에_남긴다() {
        ShopOrder o = saved();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L,
            withCustomer(command("010-1234-5678", "삼가 고인의 명복을 빕니다", 70000), null), 3L);

        assertThat(r.getCustomerId()).isNull();
        // 다른 변경이 없어도 영속 계층이 고객 null 을 반영하도록 표시한다
        assertThat(r.isCustomerUnlinked()).isTrue();
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).endsWith("고객 연결 해제");
        verifyNoInteractions(customerRegistry);
        verify(customerRepository, never()).findByBrandIdAndPhone(anyLong(), anyString());
    }

    @Test
    void 다른_건_그대로_두고_연결만_해제해도_고객_없음이_저장되게_표시한다() {
        ShopOrder o = saved();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L,
            withCustomer(command("02-555-1234", "삼가 고인의 명복을 빕니다", 70000), null), 3L);

        assertThat(r.isRevised()).isFalse();
        assertThat(r.isCustomerUnlinked()).isTrue();
        assertThat(r.getCustomerId()).isNull();
        verify(orderRepository).save(o);
    }

    @Test
    void 고객이_없던_주문은_번호를_바꿔도_번호로_연결하지_않는다() {
        ShopOrder o = saved().withCustomer(null);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.revise(ACTOR, 1L, 5L,
            withCustomer(command("010-1234-5678", "삼가 고인의 명복을 빕니다", 70000), null), 3L);

        assertThat(r.getCustomerId()).isNull();
        assertThat(r.isRevised()).isTrue();
        verifyNoInteractions(customerRegistry);
        verify(customerRepository, never()).findByBrandIdAndPhone(anyLong(), anyString());
    }

    @Test
    void 다른_고객을_고르면_그_고객으로_바꾸고_감사_로그에_남긴다() {
        ShopOrder o = saved();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);
        com.greenlink.shopcore.domain.customer.model.ShopCustomer other =
            com.greenlink.shopcore.domain.customer.model.ShopCustomer.restore(77L, 1L, 7L, "025559999", "대한상사", null,
                null, null, null, null, NOW, null);
        given(customerRepository.findByIdAndBrandId(77L, 1L)).willReturn(Optional.of(other));
        given(customerRepository.save(other)).willReturn(other);

        ShopOrder r = service.revise(ACTOR, 1L, 5L,
            withCustomer(command("02-555-1234", "삼가 고인의 명복을 빕니다", 70000), 77L), 3L);

        assertThat(r.getCustomerId()).isEqualTo(77L);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 수정: 고객 연결");
    }

    @Test
    void 발주된_주문은_버전보다_먼저_수정_불가로_거부한다() {
        ShopOrder ordered = ShopOrder.restore(5L, 3L, "S-1", 1L, 7L, ShopOrderStatus.ORDERED, saved().getDetails(),
            70000L, null, NOW, List.of(ShopOrderItem.direct("근조 바구니", "대", 1, 70000L)));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(ordered));
        assertCode(() -> service.revise(ACTOR, 1L, 5L, command("02-555-1234", "근조", 80000), 1L),
            ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);
    }

    @Test
    void 다른_브랜드면_거부하고_없는_주문은_찾을_수_없다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertThatThrownBy(() -> service.revise(ACTOR, 2L, 5L, command("02-555-1234", "근조", 80000), 3L))
            .isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(orderRepository);

        given(orderRepository.findByIdAndBrandId(9L, 1L)).willReturn(Optional.empty());
        assertCode(() -> service.revise(ACTOR, 1L, 9L, command("02-555-1234", "근조", 80000), 3L),
            ShopErrorCode.ORDER_MANAGE_NOT_FOUND);
    }
}

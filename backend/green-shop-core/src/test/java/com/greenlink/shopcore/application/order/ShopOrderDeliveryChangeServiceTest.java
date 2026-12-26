package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.service.ShopOrderDeliveryChangeService;
import com.greenlink.shopcore.application.order.service.ShopOrderDeliveryWriter;
import com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase.DeliveryChanged;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 발주된 주문 배송지 수정(#1196) — 허용·거부·정상 회귀 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderDeliveryChangeServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 14, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock ShopOrderRepository orderRepository;
    @Mock OnurimOrderGateway gateway;
    @Mock BrandAccessUseCase brandAccess;
    @Mock AuditRecorder audit;
    @Mock ShopLedgerRecorder ledger;
    ShopOrderDeliveryChangeService service;
    String progress = OnurimProgress.PENDING;

    @BeforeEach
    void setUp() {
        service = new ShopOrderDeliveryChangeService(orderRepository, gateway, brandAccess,
            new ShopOrderDeliveryWriter(orderRepository, audit, ledger));
        // 읽을 때마다 새 객체(실제 저장소처럼) — 서비스가 미리 적용한 변경이 writer 가 읽는 주문에 새지 않게
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willAnswer(inv -> Optional.of(ordered(progress)));
        given(orderRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(gateway.status(anyString())).willReturn(Optional.empty());
    }

    private static ShopOrder ordered(String progressStatus) {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 70000L, true, "처음가게", "근조화환", null, 0, null,
            53000, true, false, true, true, NOW);
        ShopOrder placed = ShopOrder.place(1L, 7L, "S-20261226-AAA111", new ShopOrderDetails("홍", "01012345678", "김",
            null, "서울 강남구 테헤란로 1", null, NOW.plusDays(1), null, null, "삼성병원", "서울", "강남구", "FUNERAL", null),
            List.of(ShopOrderItem.of(s, 1)), NOW.minusMinutes(30), 30);
        ShopOrder o = ShopOrder.restore(5L, 3L, placed.getOrderNo(), 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            placed.getDetails(), placed.getTotalAmount(), placed.getExpiresAt(), placed.getCreatedAt(), placed.getItems());
        o.markPaid(NOW.minusMinutes(20));
        o.markOrdered(500L, "DF-500");
        if (progressStatus != null) {
            o.applyProgress(new OnurimProgress(progressStatus, null, null, NOW.minusMinutes(5), "처음가게"));
        }
        return o;
    }

    private void assertCode(Runnable call, ShopErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 온우림에_먼저_반영하고_주문에_저장하며_이력을_남긴다() {
        DeliveryChanged r = service.changeDelivery(PARTNER, 1L, 5L, " 서울 서초구 강남성모병원 장례식장 ", "3호실", 3L);

        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
        verify(gateway).updateDelivery("S-20261226-AAA111", "서울 서초구 강남성모병원 장례식장", "3호실", "", 10L);
        assertThat(r.changes()).containsExactly("배송지", "빈소·호실");
        assertThat(r.vendorAccepted()).isFalse();
        ArgumentCaptor<ShopOrder> saved = ArgumentCaptor.forClass(ShopOrder.class);
        verify(orderRepository).save(saved.capture());
        ShopOrderDetails d = saved.getValue().getDetails();
        assertThat(d.deliveryAddress()).isEqualTo("서울 서초구 강남성모병원 장례식장");
        assertThat(d.deliveryAddressDetail()).isEqualTo("3호실");
        assertThat(d.placeName()).isNull();
        assertThat(saved.getValue().getTotalAmount()).isEqualTo(70000L); // 금액·상품은 그대로
        verify(ledger).sync(any());
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).contains("배송지 수정(온우림 반영)").doesNotContain("팩스");
    }

    @Test
    void 꽃집이_수락한_주문은_수락_여부를_알려_전화_안내를_띄우게_한다() {
        progress = OnurimProgress.PENDING;
        given(gateway.status("S-20261226-AAA111"))
            .willReturn(Optional.of(new OnurimOrderGateway.Status("ACCEPTED", NOW, null)));
        DeliveryChanged r = service.changeDelivery(PARTNER, 1L, 5L, "서울 서초구 강남성모병원", null, 3L);

        assertThat(r.vendorAccepted()).isTrue();
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).contains("팩스 재발송");
    }

    @Test
    void 온우림_상태를_못_읽으면_최근_진행_상태로_수락을_본다() {
        progress = OnurimProgress.ACCEPTED;
        given(gateway.status(anyString())).willThrow(new OnurimOrderException(true, null, "timeout"));
        assertThat(service.changeDelivery(PARTNER, 1L, 5L, "서울 서초구", null, 3L).vendorAccepted()).isTrue();
    }

    @Test
    void 바뀐_것이_없으면_온우림을_부르지_않는다() {
        DeliveryChanged r = service.changeDelivery(PARTNER, 1L, 5L, "삼성병원 서울 강남구 테헤란로 1", null, 3L);
        assertThat(r.changes()).isEmpty();
        verify(gateway, never()).updateDelivery(any(), any(), any(), any(), any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 배송완료_취소된_주문은_온우림을_부르지_않고_거절한다() {
        progress = OnurimProgress.DELIVERED;
        assertCode(() -> service.changeDelivery(PARTNER, 1L, 5L, "서울 서초구", null, 3L),
            ShopErrorCode.ORDER_DELIVERY_NOT_EDITABLE);
        progress = OnurimProgress.CANCELLED;
        assertCode(() -> service.changeDelivery(PARTNER, 1L, 5L, "서울 서초구", null, 3L),
            ShopErrorCode.ORDER_DELIVERY_NOT_EDITABLE);
        verify(gateway, never()).updateDelivery(any(), any(), any(), any(), any());
    }

    @Test
    void 온우림이_배송완료로_거절하면_주문은_그대로() {
        willThrow(new OnurimOrderException(false, "SHOPSVC_009", "배송완료"))
            .given(gateway).updateDelivery(any(), any(), any(), any(), any());
        assertCode(() -> service.changeDelivery(PARTNER, 1L, 5L, "서울 서초구", null, 3L),
            ShopErrorCode.ORDER_DELIVERY_NOT_EDITABLE);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 온우림_연결_실패는_실패_안내_주문은_그대로() {
        willThrow(new OnurimOrderException(true, null, "IOException"))
            .given(gateway).updateDelivery(any(), any(), any(), any(), any());
        assertCode(() -> service.changeDelivery(PARTNER, 1L, 5L, "서울 서초구", null, 3L),
            ShopErrorCode.ORDER_DELIVERY_FAILED);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 버전이_다르거나_배송지가_비면_거절() {
        assertCode(() -> service.changeDelivery(PARTNER, 1L, 5L, "서울 서초구", null, 2L),
            ShopErrorCode.ORDER_REVISE_CONFLICT);
        assertCode(() -> service.changeDelivery(PARTNER, 1L, 5L, "  ", null, 3L),
            ShopErrorCode.ORDER_DELIVERY_INVALID);
        assertCode(() -> service.changeDelivery(PARTNER, 1L, 5L, "가".repeat(201), null, 3L),
            ShopErrorCode.ORDER_DELIVERY_INVALID);
        verify(gateway, never()).updateDelivery(any(), any(), any(), any(), any());
    }

    @Test
    void 발주_전_주문은_배송지_수정_대상이_아니다() {
        ShopOrder notDispatched = ordered(null);
        // 발주 전(결제 대기) 주문 — 직원 수정(#1093) 경로를 쓴다
        ShopOrder pending = ShopOrder.restore(6L, 3L, "S-X", 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            notDispatched.getDetails(), notDispatched.getTotalAmount(), notDispatched.getExpiresAt(),
            notDispatched.getCreatedAt(), notDispatched.getItems());
        assertThat(pending.isDeliveryEditable()).isFalse();
        assertThat(notDispatched.isDeliveryEditable()).isTrue();
    }
}

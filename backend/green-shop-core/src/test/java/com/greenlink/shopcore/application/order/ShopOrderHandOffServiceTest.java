package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.service.ShopOrderHandOffService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderHandOffServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final ManagementActor SUPER = new ManagementActor(1L, null, ShopRole.SUPER_ADMIN);
    private static final ManagementActor BRAND = new ManagementActor(6L, 7L, ShopRole.BRAND_ADMIN);

    @Mock com.greenlink.shopcore.application.audit.service.AuditRecorder audit;
    @Mock ShopOrderRepository orderRepository;
    @Mock OnurimOrderGateway gateway;
    @Mock BrandAccessUseCase brandAccess;

    private ShopOrderHandOffService service(boolean testPayment) {
        return new ShopOrderHandOffService(orderRepository, gateway, brandAccess,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE), testPayment, audit,
            new com.greenlink.shopcore.application.order.service.ShopOrderHandOffWriter(orderRepository, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)));
    }

    private static ShopOrder order(String eventKind, String sido, String sigungu, String receiverPhone,
                                   LocalDateTime deliveryAt, String ribbonLeft) {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 60000L, true, "가게", "상품", null, 0, null,
            50000, true, false, true, true, NOW);
        ShopOrder placed = ShopOrder.place(1L, 7L, "S-20261205-ABC234", new ShopOrderDetails("홍길동", "01012345678",
            "김철수", receiverPhone, "주소 1", "3층", deliveryAt, ribbonLeft, "축 결혼", "가상웨딩홀", sido, sigungu,
            eventKind, "요청"), List.of(ShopOrderItem.of(s, 2)), NOW.minusMinutes(5), 30);
        return ShopOrder.restore(5L, 0L, placed.getOrderNo(), 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            placed.getDetails(), placed.getTotalAmount(), placed.getExpiresAt(), placed.getCreatedAt(), placed.getItems());
    }

    private static ShopOrder wedding() {
        return order("WEDDING", "서울", "강남구", null, LocalDateTime.of(2026, 12, 6, 12, 30), null);
    }

    private void stored(ShopOrder o) {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.findById(5L)).willReturn(Optional.of(o));
    }

    private OnurimOrderRequest sentRequest() {
        ArgumentCaptor<OnurimOrderRequest> captor = ArgumentCaptor.forClass(OnurimOrderRequest.class);
        verify(gateway).place(captor.capture());
        return captor.getValue();
    }

    @Test
    void 테스트_결제는_결제_완료_후_바로_온우림에_발주하고_주문번호를_남긴다() {
        ShopOrder o = wedding();
        stored(o);
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(500L, "DF-500"));

        ShopOrder result = service(true).markPaidForTest(SUPER, 1L, 5L);

        assertThat(result.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        assertThat(result.getHandOff().onurimOrderNumber()).isEqualTo("DF-500");
        assertThat(result.getHandOff().paidAt()).isEqualTo(NOW);
        assertThat(result.getHandOff().attempts()).isEqualTo(1);
    }

    @Test
    void 온우림_표기로_바꿔_보낸다_결혼식은_30분_전_예약발송_받는분_휴대폰_없으면_주문자에게만() {
        ShopOrder o = wedding();
        stored(o);
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(500L, "DF-500"));

        service(true).markPaidForTest(SUPER, 1L, 5L);

        OnurimOrderRequest r = sentRequest();
        assertThat(r.externalRef()).isEqualTo("S-20261205-ABC234");
        assertThat(r.orderingCompanyId()).isEqualTo(7L);
        assertThat(r.vendorCompanyId()).isEqualTo(3L);
        assertThat(r.items()).containsExactly(new OnurimOrderRequest.Item(101L, 2));
        assertThat(r.expectedTotalAmount()).isEqualTo(100_000L);
        assertThat(r.sido()).isEqualTo("서울특별시");
        assertThat(r.sigungu()).isEqualTo("강남구");
        assertThat(r.deliveryDate()).isEqualTo("2026-12-06");
        assertThat(r.deliveryTimeType()).isEqualTo("까지");
        assertThat(r.deliveryTimeHour()).isEqualTo("12");
        assertThat(r.deliveryTimeMinute()).isEqualTo("30");
        assertThat(r.eventType()).isEqualTo("결혼식");
        assertThat(r.placeName()).isEqualTo("가상웨딩홀");
        assertThat(r.ribbonLeft()).isEqualTo("홍길동");
        assertThat(r.ordererPhone()).isEqualTo("010-1234-5678");
        assertThat(r.recipientPhone()).isEmpty();
        assertThat(r.sendPhotoToOrderer()).isTrue();
        assertThat(r.sendPhotoToRecipient()).isFalse();
        assertThat(r.messageSchedule()).isEqualTo("scheduled");
        assertThat(r.scheduledMessageHour()).isEqualTo("12");
        assertThat(r.scheduledMessageMinute()).isEqualTo("00");
        assertThat(r.vendorMemo()).isEqualTo("요청");
    }

    @Test
    void 장례식은_즉시_발송_세종은_온우림_표기_받는분_휴대폰이_있으면_받는분에게도() {
        ShopOrder o = order("FUNERAL", "세종", "세종시", "010-9999-8888", LocalDateTime.of(2026, 12, 6, 0, 10), "OO 드림");
        stored(o);
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(500L, "DF-500"));

        service(true).markPaidForTest(SUPER, 1L, 5L);

        OnurimOrderRequest r = sentRequest();
        assertThat(r.sido()).isEqualTo("세종특별자치시");
        assertThat(r.sigungu()).isEqualTo("세종시");
        assertThat(r.eventType()).isEqualTo("장례식");
        assertThat(r.ribbonLeft()).isEqualTo("OO 드림");
        assertThat(r.recipientPhone()).isEqualTo("010-9999-8888");
        assertThat(r.sendPhotoToRecipient()).isTrue();
        assertThat(r.messageSchedule()).isEqualTo("immediate");
        assertThat(r.scheduledMessageHour()).isNull();
    }

    @Test
    void 결혼식_예약발송이_자정을_넘기면_배송_날짜_00시00분() {
        ShopOrder o = order("WEDDING", "서울", "강남구", null, LocalDateTime.of(2026, 12, 6, 0, 20), null);
        stored(o);
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(500L, "DF-500"));

        service(true).markPaidForTest(SUPER, 1L, 5L);

        OnurimOrderRequest r = sentRequest();
        assertThat(r.scheduledMessageHour()).isEqualTo("00");
        assertThat(r.scheduledMessageMinute()).isEqualTo("00");
    }

    @Test
    void 연결_실패는_결제_완료로_두고_5분_뒤_다시_시도한다() {
        ShopOrder o = wedding();
        stored(o);
        given(gateway.place(any())).willThrow(new OnurimOrderException(true, null, "IOException"));

        ShopOrder result = service(true).markPaidForTest(SUPER, 1L, 5L);

        assertThat(result.getStatus()).isEqualTo(ShopOrderStatus.PAID);
        assertThat(result.getHandOff().attempts()).isEqualTo(1);
        assertThat(result.getHandOff().nextAttemptAt()).isEqualTo(NOW.plusMinutes(5));
        assertThat(result.getHandOff().failReason()).contains("온우림 연결 실패");
    }

    @Test
    void 온우림이_거절하면_바로_발주_실패와_이유를_남긴다() {
        ShopOrder o = wedding();
        stored(o);
        given(gateway.place(any())).willThrow(new OnurimOrderException(false, "SHOPSVC_003", "상품 금액이 변경되었습니다."));

        ShopOrder result = service(true).markPaidForTest(SUPER, 1L, 5L);

        assertThat(result.getStatus()).isEqualTo(ShopOrderStatus.ORDER_FAILED);
        assertThat(result.getHandOff().failReason()).isEqualTo("온우림 상품 금액이 주문 때와 달라요");
        assertThat(result.getHandOff().nextAttemptAt()).isNull();
    }

    @Test
    void 테스트_결제는_설정이_꺼졌거나_슈퍼관리자가_아니면_거절한다() {
        assertThatThrownBy(() -> service(false).markPaidForTest(SUPER, 1L, 5L))
            .isInstanceOf(ShopBusinessException.class).extracting("errorCode")
            .isEqualTo(ShopErrorCode.ORDER_TEST_PAYMENT_DISABLED);
        assertThatThrownBy(() -> service(true).markPaidForTest(BRAND, 1L, 5L))
            .isInstanceOf(ShopBusinessException.class).extracting("errorCode")
            .isEqualTo(ShopErrorCode.ORDER_TEST_PAYMENT_DISABLED);
        verify(gateway, never()).place(any());
    }

    @Test
    void 이미_결제됐거나_만료된_주문은_결제_완료로_바꾸지_않는다() {
        ShopOrder o = wedding();
        o.markPaid(NOW);
        stored(o);

        assertThatThrownBy(() -> service(true).markPaidForTest(SUPER, 1L, 5L))
            .isInstanceOf(ShopBusinessException.class).extracting("errorCode")
            .isEqualTo(ShopErrorCode.ORDER_STATE_INVALID);
        verify(gateway, never()).place(any());
    }

    @Test
    void 발주_실패는_슈퍼관리자가_다시_시도할_수_있다() {
        ShopOrder o = wedding();
        o.markPaid(NOW);
        o.markAttemptFailed("거절", false, NOW, 12, java.time.Duration.ofMinutes(5));
        stored(o);
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(500L, "DF-500"));

        assertThatThrownBy(() -> service(true).retryFailed(BRAND, 1L, 5L))
            .isInstanceOf(ShopBusinessException.class).extracting("errorCode")
            .isEqualTo(ShopErrorCode.ORDER_MANAGE_FORBIDDEN);

        ShopOrder result = service(true).retryFailed(SUPER, 1L, 5L);
        assertThat(result.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
    }

    @Test
    void 스케줄러는_시도_시각이_지난_결제_완료_주문을_보내고_이미_발주된_주문은_건너뛴다() {
        ShopOrder due = wedding();
        due.markPaid(NOW.minusMinutes(10));
        stored(due);
        given(orderRepository.findDueForOnurim(NOW, 50)).willReturn(List.of(due));
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(500L, "DF-500"));

        assertThat(service(false).handOffDue()).isEqualTo(1);
        assertThat(due.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);

        service(false).handOff(5L);
        verify(gateway, org.mockito.Mockito.times(1)).place(any());
    }

    @Test
    void 스케줄러는_한_주문의_예상_못_한_오류에도_나머지를_계속_보낸다() {
        ShopOrder broken = wedding();
        broken.markPaid(NOW.minusMinutes(10));
        ShopOrder ok = ShopOrder.restore(6L, 0L, "S-20261205-XYZ789", 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            broken.getDetails(), broken.getTotalAmount(), NOW.plusMinutes(30), NOW, broken.getItems());
        ok.markPaid(NOW.minusMinutes(10));
        given(orderRepository.findDueForOnurim(NOW, 50)).willReturn(List.of(broken, ok));
        given(orderRepository.findById(5L)).willThrow(new IllegalStateException("db"));
        given(orderRepository.findById(6L)).willReturn(Optional.of(ok));
        given(gateway.place(any())).willReturn(new OnurimOrderGateway.Placed(501L, "DF-501"));

        assertThat(service(false).handOffDue()).isEqualTo(2);
        assertThat(ok.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
    }

    @Test
    void 지역이_없는_예전_주문은_보내지_않고_발주_실패로_둔다() {
        ShopOrder legacy = ShopOrder.restore(5L, 0L, "S-OLD", 1L, 7L, ShopOrderStatus.PAID,
            new ShopOrderDetails("홍", "01012345678", "김", null, "주소", null, NOW.plusDays(1), null, null,
                null, null, null, null, null), 0, NOW.plusMinutes(30), NOW, wedding().getItems());
        legacy.withHandOff(new com.greenlink.shopcore.domain.order.model.OnurimHandOff(NOW, null, null, 0, NOW, null));
        given(orderRepository.findById(5L)).willReturn(Optional.of(legacy));

        service(false).handOff(5L);

        assertThat(legacy.getStatus()).isEqualTo(ShopOrderStatus.ORDER_FAILED);
        assertThat(legacy.getHandOff().failReason()).contains("지역");
        verify(gateway, never()).place(any());
    }
}

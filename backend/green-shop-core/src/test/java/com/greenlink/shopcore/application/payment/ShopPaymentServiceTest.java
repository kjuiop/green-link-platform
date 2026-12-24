package com.greenlink.shopcore.application.payment;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.payment.dto.PaymentApproval;
import com.greenlink.shopcore.application.payment.port.PaymentGateway;
import com.greenlink.shopcore.application.payment.port.PaymentGatewayException;
import com.greenlink.shopcore.application.payment.service.ShopPaymentRecorder;
import com.greenlink.shopcore.application.payment.service.ShopPaymentService;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderPayment;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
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
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopPaymentServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 10, 0);
    private static final String ORDER_NO = "S-20261207-ABC234";

    @Mock ShopBrandRepository brandRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock PaymentGateway gateway;
    @Mock SiteSettingQuery siteSettings;
    @Mock SignupRateLimiter rateLimiter;

    private ShopPaymentService service;

    @BeforeEach
    void setUp() {
        service = service(true);
        keys("test_gck_a", "test_gsk_b");
        given(rateLimiter.tryAcquire(any(), anyString())).willReturn(true);
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
        given(orderRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
    }

    /** testKeysAllowed: 개발 서버 true, 운영 서버 false */
    private ShopPaymentService service(boolean testKeysAllowed) {
        return new ShopPaymentService(brandRepository, orderRepository, new ShopPaymentRecorder(orderRepository, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)),
            gateway, siteSettings, rateLimiter, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE), testKeysAllowed);
    }

    private void keys(String clientKey, String secretKey) {
        given(siteSettings.value(SiteSettingKey.TOSS_CLIENT_KEY)).willReturn(Optional.ofNullable(clientKey));
        given(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).willReturn(Optional.ofNullable(secretKey));
    }

    /** 총액 120,000원, 10분 전 접수(기한 30분) */
    private static ShopOrder pending(LocalDateTime placedAt) {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 60000L, true, "가게", "상품", null, 0, null,
            50000, true, false, true, true, NOW);
        ShopOrder placed = ShopOrder.place(1L, 7L, ORDER_NO, new ShopOrderDetails("홍길동", "01012345678",
            "김철수", null, "주소 1", null, NOW.plusDays(1), null, "축 결혼", "웨딩홀", "서울", "강남구",
            "WEDDING", null), List.of(ShopOrderItem.of(s, 2)), placedAt, 30);
        return ShopOrder.restore(5L, 0L, ORDER_NO, 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            placed.getDetails(), placed.getTotalAmount(), placed.getExpiresAt(), placed.getCreatedAt(), placed.getItems());
    }

    private void stored(ShopOrder found, ShopOrder locked) {
        given(orderRepository.findByBrandIdAndOrderNo(1L, ORDER_NO)).willReturn(Optional.of(found));
        given(orderRepository.findByIdForUpdate(5L)).willReturn(Optional.of(locked));
    }

    private void approves(String paymentKey, long amount) {
        given(gateway.confirm(paymentKey, ORDER_NO, amount))
            .willReturn(new PaymentApproval(paymentKey, ORDER_NO, "카드", amount, NOW.minusSeconds(3)));
    }

    @Test
    void 금액이_맞으면_토스_승인_후_결제_정보와_함께_결제_완료되고_발주가_예약된다() {
        stored(pending(NOW.minusMinutes(10)), pending(NOW.minusMinutes(10)));
        approves("pk_1", 120000);

        ShopOrder paid = service.confirm("ai-flower", " s-20261207-abc234 ", "pk_1", 120000, "1.1.1.1");

        assertThat(paid.getStatus()).isEqualTo(ShopOrderStatus.PAID);
        assertThat(paid.getPayment()).isEqualTo(new ShopOrderPayment("TOSS", "pk_1", "카드", 120000, NOW.minusSeconds(3)));
        assertThat(paid.getHandOff().nextAttemptAt()).isEqualTo(NOW);
        verify(orderRepository).save(paid);
    }

    @Test
    void 금액이_다르거나_결제할_수_없는_주문이면_토스를_부르지_않는다() {
        stored(pending(NOW.minusMinutes(10)), pending(NOW.minusMinutes(10)));
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 1000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_AMOUNT_MISMATCH);

        ShopOrder expiredTime = pending(NOW.minusMinutes(31));
        stored(expiredTime, expiredTime);
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_EXPIRED);

        ShopOrder expired = pending(NOW.minusMinutes(31));
        expired.expire(NOW);
        stored(expired, expired);
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_ORDER_NOT_PAYABLE);

        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, " ", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_INVALID);
        given(orderRepository.findByBrandIdAndOrderNo(1L, "S-NONE")).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.confirm("ai-flower", "S-NONE", "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.ORDER_MANAGE_NOT_FOUND);
        verify(gateway, never()).confirm(anyString(), anyString(), anyLong());
    }

    @Test
    void 같은_결제_키로_다시_오면_토스를_다시_부르지_않고_그대로_성공() {
        ShopOrder paid = pending(NOW.minusMinutes(10));
        paid.markPaid(NOW.minusMinutes(1), new ShopOrderPayment("TOSS", "pk_1", "카드", 120000, NOW.minusMinutes(1)));
        stored(paid, paid);

        assertThat(service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1")).isSameAs(paid);
        verify(gateway, never()).confirm(anyString(), anyString(), anyLong());

        // 다른 결제 키는 이미 결제된 주문이라 거부
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_2", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_ORDER_NOT_PAYABLE);
    }

    @Test
    void 동시에_온_같은_승인은_잠금_후_이미_기록된_것을_보고_성공() {
        ShopOrder alreadyPaid = pending(NOW.minusMinutes(10));
        alreadyPaid.markPaid(NOW, new ShopOrderPayment("TOSS", "pk_1", "카드", 120000, NOW));
        stored(pending(NOW.minusMinutes(10)), alreadyPaid);
        approves("pk_1", 120000);

        assertThat(service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1").getStatus())
            .isEqualTo(ShopOrderStatus.PAID);
        verify(gateway, never()).cancel(anyString(), anyString());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 승인_사이에_만료됐으면_토스_결제를_취소하고_기한_경과로_알린다() {
        ShopOrder locked = pending(NOW.minusMinutes(31));
        locked.expire(NOW);
        stored(pending(NOW.minusMinutes(10)), locked);
        approves("pk_1", 120000);

        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_EXPIRED);
        verify(gateway).cancel(anyString(), anyString());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 토스가_다른_금액으로_승인하면_취소하고_받지_않는다() {
        stored(pending(NOW.minusMinutes(10)), pending(NOW.minusMinutes(10)));
        given(gateway.confirm("pk_1", ORDER_NO, 120000))
            .willReturn(new PaymentApproval("pk_1", ORDER_NO, "카드", 100, NOW));

        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_AMOUNT_MISMATCH);
        verify(gateway).cancel(anyString(), anyString());
    }

    @Test
    void 토스_거절_사유는_고객_문구로_전하고_설정_오류는_일반_안내() {
        stored(pending(NOW.minusMinutes(10)), pending(NOW.minusMinutes(10)));
        willThrow(new PaymentGatewayException("REJECT_CARD_PAYMENT", "한도초과 혹은 잔액부족으로 결제에 실패했습니다.", "x"))
            .given(gateway).confirm("pk_1", ORDER_NO, 120000);
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.PAYMENT_FAILED);
                assertThat(e.getMessage()).isEqualTo("한도초과 혹은 잔액부족으로 결제에 실패했습니다.");
            });

        willThrow(new PaymentGatewayException("UNAUTHORIZED_KEY", null, "x"))
            .given(gateway).confirm("pk_2", ORDER_NO, 120000);
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_2", 120000, "1.1.1.1"))
            .hasMessage(ShopErrorCode.PAYMENT_FAILED.getMessage());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 요청_한도를_넘으면_거부() {
        given(rateLimiter.tryAcquire(SignupRateLimiter.Bucket.PAYMENT_CONFIRM, "1.1.1.1")).willReturn(false);
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.ORDER_RATE_LIMITED);
    }

    @Test
    void 결제창_설정은_두_키가_있고_테스트_운영이_같을_때만() {
        given(siteSettings.value(SiteSettingKey.TOSS_CLIENT_KEY)).willReturn(Optional.of("test_gck_a"));
        given(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).willReturn(Optional.of("test_gsk_b"));
        assertThat(service.config("ai-flower").clientKey()).isEqualTo("test_gck_a");

        given(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).willReturn(Optional.of("live_gsk_b"));
        assertThatThrownBy(() -> service.config("ai-flower"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_NOT_CONFIGURED);

        given(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.config("ai-flower"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_NOT_CONFIGURED);
    }

    @Test
    void 운영_서버는_테스트_키면_결제창을_열지_않고_승인도_토스를_부르지_않고_거부() {
        ShopPaymentService prod = service(false);
        stored(pending(NOW.minusMinutes(10)), pending(NOW.minusMinutes(10)));
        approves("pk_1", 120000);

        assertThatThrownBy(() -> prod.config("ai-flower"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_NOT_CONFIGURED);
        assertThatThrownBy(() -> prod.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_NOT_CONFIGURED);
        verify(gateway, never()).confirm(anyString(), anyString(), anyLong());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 운영_서버도_live_키면_결제창이_열리고_결제_완료된다() {
        ShopPaymentService prod = service(false);
        keys("live_gck_a", "live_gsk_b");
        stored(pending(NOW.minusMinutes(10)), pending(NOW.minusMinutes(10)));
        approves("pk_1", 120000);

        assertThat(prod.config("ai-flower").clientKey()).isEqualTo("live_gck_a");
        assertThat(prod.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1").getStatus())
            .isEqualTo(ShopOrderStatus.PAID);
    }

    @Test
    void 키가_없으면_승인_요청도_토스를_부르지_않고_거부() {
        keys("test_gck_a", null);
        stored(pending(NOW.minusMinutes(10)), pending(NOW.minusMinutes(10)));
        assertThatThrownBy(() -> service.confirm("ai-flower", ORDER_NO, "pk_1", 120000, "1.1.1.1"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.PAYMENT_NOT_CONFIGURED);
        verify(gateway, never()).confirm(anyString(), anyString(), anyLong());
    }

    @Test
    void 테스트_결제는_결제_정보_없이_결제_완료되고_결제_키로_다시_승인되지_않는다() {
        ShopOrder order = pending(NOW.minusMinutes(10));
        assertThat(order.markPaid(NOW)).isTrue();
        assertThat(order.getPayment()).isNull();
        assertThat(order.isPaidWith("pk_1")).isFalse();
        assertThat(order.markPaid(NOW, new ShopOrderPayment("TOSS", "pk_1", "카드", 1, NOW))).isFalse();
    }
}

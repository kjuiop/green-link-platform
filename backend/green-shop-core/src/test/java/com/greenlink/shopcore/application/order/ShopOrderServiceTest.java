package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.ai.port.AiUsageLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.order.dto.PlaceOrderCommand;
import com.greenlink.shopcore.application.order.service.OrderNoGenerator;
import com.greenlink.shopcore.application.order.service.ShopOrderService;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 10, 0);
    private static final String IP = "1.1.1.1";
    private static final String USER = "session:11111111-2222-3333-4444-555555555555";

    @Mock ShopBrandRepository brandRepository;
    @Mock BrandSaleSettingRepository saleSettingRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock SignupRateLimiter rateLimiter;
    @Mock OrderNoGenerator orderNoGenerator;
    @Mock AiUsageLimiter aiUsageLimiter;
    @Mock com.greenlink.shopcore.application.order.usecase.ShopOrderProgressUseCase progress;
    @Mock com.greenlink.shopcore.application.customer.service.ShopCustomerRegistry customerRegistry;

    ShopOrderService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new ShopOrderService(brandRepository, saleSettingRepository, orderRepository, rateLimiter,
            orderNoGenerator, aiUsageLimiter, clock, 30, 3, progress, customerRegistry, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class));
    }

    private static BrandSaleSetting setting(long id, long vendor, Long salePrice, boolean display, boolean sellable, long onurimPrice) {
        return BrandSaleSetting.of(id, 1L, 100 + id, vendor, salePrice, display, "가게" + vendor, "상품" + id,
            null, 0, null, onurimPrice, true, false, true, sellable, NOW);
    }

    private static PlaceOrderCommand command(PlaceOrderCommand.Line... lines) {
        return new PlaceOrderCommand("홍길동", "010-1234-5678", "김철수", "010-9999-8888", "서울시", null,
            NOW.plusDays(1), null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null, List.of(lines));
    }

    private void brand() {
        given(brandRepository.findBySlug("ai-flower")).willReturn(Optional.of(ShopBrand.of(1L, 7L, "AI flower", "ai-flower", null)));
    }

    private void allowRate() {
        given(rateLimiter.tryAcquire(any(), anyString())).willReturn(true);
    }

    private void saved() {
        given(orderRepository.save(any(ShopOrder.class))).willAnswer(i -> i.getArgument(0));
    }

    @Test
    void 정상_접수하면_서버가_계산한_금액과_브랜드_회사_스냅샷으로_저장한다() {
        allowRate();
        brand();
        saved();
        given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of(
            setting(1, 3, 60000L, true, true, 50000), setting(2, 3, 30000L, true, true, 20000)));
        given(orderNoGenerator.next(NOW.toLocalDate())).willReturn("S-20261202-ABC234");
        given(orderRepository.existsByBrandIdAndOrderNo(1L, "S-20261202-ABC234")).willReturn(false);

        ShopOrder order = service.place(" AI-Flower ", command(new PlaceOrderCommand.Line(1L, 2), new PlaceOrderCommand.Line(2L, 1)), IP, USER);

        assertThat(order.getTotalAmount()).isEqualTo(150000L);
        assertThat(order.getBrandId()).isEqualTo(1L);
        assertThat(order.getCompanyId()).isEqualTo(7L);
        assertThat(order.getStatus()).isEqualTo(ShopOrderStatus.PAYMENT_PENDING);
        assertThat(order.getOrderNo()).isEqualTo("S-20261202-ABC234");
        assertThat(order.getExpiresAt()).isEqualTo(NOW.plusMinutes(30));
        verify(rateLimiter).tryAcquire(Bucket.ORDER_CREATE, IP);
        verify(aiUsageLimiter).reset(USER);
    }

    private void normalOrder() {
        allowRate();
        brand();
        saved();
        given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of(
            setting(1, 3, 60000L, true, true, 50000)));
        given(orderNoGenerator.next(NOW.toLocalDate())).willReturn("S-20261202-ABC234");
        given(orderRepository.existsByBrandIdAndOrderNo(1L, "S-20261202-ABC234")).willReturn(false);
    }

    @Test
    void 로그인한_같은_브랜드_회원이면_보내는_분_번호와_상관없이_회원에_연결한다() {
        normalOrder();
        given(customerRegistry.recordMemberOrder(1L, 30L, NOW, NOW)).willReturn(30L);

        ShopOrder order = service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER, member(30L, 1L));

        assertThat(order.getCustomerId()).isEqualTo(30L);
        verify(customerRegistry, never()).recordOrder(any(), any(), any(), any(), any());
    }

    @Test
    void 다른_브랜드_회원_토큰이거나_회원이_없으면_보내는_분_번호로_연결한다() {
        normalOrder();
        given(customerRegistry.recordOrder(1L, 7L, "01012345678", "홍길동", NOW)).willReturn(55L);
        given(customerRegistry.recordMemberOrder(1L, 31L, NOW, NOW)).willReturn(null);

        assertThat(service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER, member(30L, 2L))
            .getCustomerId()).isEqualTo(55L);
        assertThat(service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER, member(31L, 1L))
            .getCustomerId()).isEqualTo(55L);
        verify(customerRegistry, never()).recordMemberOrder(1L, 30L, NOW, NOW);
    }

    @Test
    void 접수하면_보내는_분_휴대폰으로_고객을_찾거나_만들어_주문에_연결한다() {
        normalOrder();
        given(customerRegistry.recordOrder(1L, 7L, "01012345678", "홍길동", NOW)).willReturn(55L);

        ShopOrder order = service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER);

        assertThat(order.getCustomerId()).isEqualTo(55L);
    }

    @Test
    void 같은_번호_동시_주문으로_고객_생성이_충돌하면_한_번_더_찾아_연결한다() {
        normalOrder();
        given(customerRegistry.recordOrder(1L, 7L, "01012345678", "홍길동", NOW))
            .willThrow(new org.springframework.dao.DataIntegrityViolationException("uk_shop_customers_brand_phone"))
            .willReturn(55L);

        ShopOrder order = service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER);

        assertThat(order.getCustomerId()).isEqualTo(55L);
        verify(customerRegistry, org.mockito.Mockito.times(2)).recordOrder(1L, 7L, "01012345678", "홍길동", NOW);
    }

    @Test
    void 고객_연결이_다시_실패해도_주문은_고객_없이_접수한다() {
        normalOrder();
        given(customerRegistry.recordOrder(1L, 7L, "01012345678", "홍길동", NOW))
            .willThrow(new org.springframework.dao.DataIntegrityViolationException("uk"))
            .willThrow(new IllegalStateException("db"));

        ShopOrder order = service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER);

        assertThat(order.getCustomerId()).isNull();
        verify(orderRepository).save(any(ShopOrder.class));
    }

    @Test
    void 배송_일시가_지금부터_3시간_이내면_거부한다() {
        allowRate();
        brand();
        given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of(
            setting(1, 3, 60000L, true, true, 50000)));
        PlaceOrderCommand soon = new PlaceOrderCommand("홍길동", "010-1234-5678", "김철수", null, "서울시", null,
            NOW.plusHours(2).plusMinutes(59), null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null,
            List.of(new PlaceOrderCommand.Line(1L, 1)));

        assertThatThrownBy(() -> service.place("ai-flower", soon, IP, USER))
            .isInstanceOf(ShopBusinessException.class).extracting("errorCode")
            .isEqualTo(ShopErrorCode.ORDER_DELIVERY_AT_INVALID);
        verify(orderRepository, never()).save(any());
        verify(customerRegistry, never()).recordOrder(any(), any(), any(), any(), any());
    }

    @Test
    void 존재하지_않는_브랜드_주소면_거부한다() {
        allowRate();
        given(brandRepository.findBySlug("nope")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.place("nope", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.BRAND_NOT_FOUND));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 다른_브랜드의_상품_번호를_보내면_조회되지_않아_거부한다() {
        allowRate();
        brand();
        given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of());

        assertThatThrownBy(() -> service.place("ai-flower", command(new PlaceOrderCommand.Line(999L, 1)), IP, USER))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_PRODUCT_NOT_AVAILABLE));
        verify(orderRepository, never()).save(any());
        verify(aiUsageLimiter, never()).reset(any());
    }

    @Test
    void 노출이_꺼졌거나_판매불가이거나_역마진인_상품은_거부한다() {
        allowRate();
        brand();
        for (BrandSaleSetting hidden : List.of(
            setting(1, 3, 60000L, false, true, 50000),
            setting(1, 3, 60000L, true, false, 50000),
            setting(1, 3, 50000L, true, true, 50000),
            setting(1, 3, null, true, true, 50000))) {
            given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of(hidden));

            assertThatThrownBy(() -> service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER))
                .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_PRODUCT_NOT_AVAILABLE));
        }
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 같은_상품을_두_줄로_보내면_거부한다() {
        allowRate();
        brand();

        assertThatThrownBy(() -> service.place("ai-flower",
            command(new PlaceOrderCommand.Line(1L, 1), new PlaceOrderCommand.Line(1L, 2)), IP, USER))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_ITEM_INVALID));
    }

    @Test
    void 수주사가_다른_상품이_섞이면_거부한다() {
        allowRate();
        brand();
        given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of(
            setting(1, 3, 60000L, true, true, 50000), setting(2, 4, 60000L, true, true, 50000)));

        assertThatThrownBy(() -> service.place("ai-flower",
            command(new PlaceOrderCommand.Line(1L, 1), new PlaceOrderCommand.Line(2L, 1)), IP, USER))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_VENDOR_MIXED));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 접수_한도를_넘으면_다른_처리_없이_거부한다() {
        given(rateLimiter.tryAcquire(Bucket.ORDER_CREATE, IP)).willReturn(false);

        assertThatThrownBy(() -> service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_RATE_LIMITED));
        verify(brandRepository, never()).findBySlug(anyString());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 주문번호가_겹치면_다시_만들고_계속_겹치면_실패한다() {
        allowRate();
        brand();
        saved();
        given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of(setting(1, 3, 60000L, true, true, 50000)));
        given(orderNoGenerator.next(NOW.toLocalDate())).willReturn("S-20261202-AAAAAA", "S-20261202-BBBBBB");
        given(orderRepository.existsByBrandIdAndOrderNo(1L, "S-20261202-AAAAAA")).willReturn(true);
        given(orderRepository.existsByBrandIdAndOrderNo(1L, "S-20261202-BBBBBB")).willReturn(false);

        assertThat(service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER).getOrderNo())
            .isEqualTo("S-20261202-BBBBBB");
    }

    @Test
    void 주문번호가_세_번_모두_겹치면_저장하지_않는다() {
        allowRate();
        brand();
        given(saleSettingRepository.findAllByIdInAndBrandId(any(), eq(1L))).willReturn(List.of(setting(1, 3, 60000L, true, true, 50000)));
        given(orderNoGenerator.next(NOW.toLocalDate())).willReturn("S-20261202-AAAAAA");
        given(orderRepository.existsByBrandIdAndOrderNo(anyLong(), anyString())).willReturn(true);

        assertThatThrownBy(() -> service.place("ai-flower", command(new PlaceOrderCommand.Line(1L, 1)), IP, USER))
            .isInstanceOf(IllegalStateException.class);
        verify(orderRepository, never()).save(any());
    }

    private ShopOrder existingOrder() {
        return ShopOrder.place(1L, 7L, "S-20261202-ABC234",
            command(new PlaceOrderCommand.Line(1L, 1)).toDetails(),
            List.of(com.greenlink.shopcore.domain.order.model.ShopOrderItem.of(setting(1, 3, 60000L, true, true, 50000), 1)),
            NOW, 30);
    }

    @Test
    void 주문번호와_주문자_휴대폰이_맞으면_조회된다() {
        allowRate();
        brand();
        given(orderRepository.findByBrandIdAndOrderNo(1L, "S-20261202-ABC234")).willReturn(Optional.of(existingOrder()));

        ShopOrder found = service.lookup("ai-flower", " s-20261202-abc234 ", "01012345678", IP);

        assertThat(found.getOrderNo()).isEqualTo("S-20261202-ABC234");
        verify(rateLimiter).tryAcquire(Bucket.ORDER_LOOKUP, IP);
    }

    @Test
    void 번호가_없거나_휴대폰이_다르면_똑같은_오류로_거부한다() {
        allowRate();
        brand();
        given(orderRepository.findByBrandIdAndOrderNo(1L, "S-20261202-ABC234")).willReturn(Optional.of(existingOrder()));
        given(orderRepository.findByBrandIdAndOrderNo(1L, "S-NONE")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.lookup("ai-flower", "S-20261202-ABC234", "01000000000", IP))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_NOT_FOUND));
        assertThatThrownBy(() -> service.lookup("ai-flower", "S-NONE", "01012345678", IP))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_NOT_FOUND));
    }

    @Test
    void 직원이_접수한_주문은_번호와_휴대폰이_맞아도_고객_조회에_나오지_않는다() {
        allowRate();
        brand();
        ShopOrder staff = ShopOrder.receive(1L, 7L, "S-20261202-STAFF1",
            new com.greenlink.shopcore.domain.order.model.ShopOrderDetails("홍길동", "01012345678", "김", null, "주소", null,
                NOW.plusDays(1), null, null, null, null, null, null, null),
            List.of(com.greenlink.shopcore.domain.order.model.ShopOrderItem.direct("꽃", null, 1, 1000)),
            new com.greenlink.shopcore.domain.order.model.ShopOrderIntake(
                com.greenlink.shopcore.domain.order.model.OrderChannel.PHONE, 10L, "직원", null, null, null, null, null, 0,
                null, null), NOW);
        given(orderRepository.findByBrandIdAndOrderNo(1L, "S-20261202-STAFF1")).willReturn(Optional.of(staff));

        assertThatThrownBy(() -> service.lookup("ai-flower", "S-20261202-STAFF1", "01012345678", IP))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_NOT_FOUND));
    }

    @Test
    void 조회_한도를_넘으면_거부한다() {
        given(rateLimiter.tryAcquire(Bucket.ORDER_LOOKUP, IP)).willReturn(false);

        assertThatThrownBy(() -> service.lookup("ai-flower", "S-1", "01012345678", IP))
            .isInstanceOfSatisfying(ShopBusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_RATE_LIMITED));
        verify(orderRepository, never()).findByBrandIdAndOrderNo(any(), anyString());
    }

    /** 회원 토큰(발급 시각 = NOW) */
    private static com.greenlink.shopcore.application.customerauth.dto.CustomerToken member(Long customerId, Long brandId) {
        return new com.greenlink.shopcore.application.customerauth.dto.CustomerToken(customerId, brandId,
            NOW.atZone(java.time.ZoneId.of("Asia/Seoul")).toInstant());
    }
}

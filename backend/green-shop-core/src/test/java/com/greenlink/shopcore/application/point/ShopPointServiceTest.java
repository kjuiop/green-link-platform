package com.greenlink.shopcore.application.point;

import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.customerauth.service.CustomerTokenResolver;
import com.greenlink.shopcore.application.point.dto.PointSummary;
import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.application.point.service.ShopPointService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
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
import java.time.Instant;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopPointServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 10, 0);
    private static final LocalDateTime JOINED = NOW.minusDays(10);
    private static final ManagementActor ACTOR = new ManagementActor(6L, 7L, ShopRole.BRAND_ADMIN);

    @Mock CustomerTokenResolver tokenResolver;
    @Mock ShopCustomerRepository customerRepository;
    @Mock ShopOrderRepository orderRepository;
    @Mock ShopPointRepository pointRepository;
    @Mock ShopPointLedger ledger;
    @Mock BrandAccessUseCase brandAccess;
    @Mock IdentityVerifier identityVerifier;

    ShopPointService service;
    ShopCustomer member;

    @BeforeEach
    void setUp() {
        service = new ShopPointService(tokenResolver, customerRepository, orderRepository, pointRepository, ledger,
            brandAccess, identityVerifier, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        member = ShopCustomer.restore(30L, 1L, 7L, "01012345678", "김민수", ShopCustomerType.MEMBER, null, null, null,
            null, NOW.minusDays(100), null).withAccount(new MemberAccount("minsu01", "hash", MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", JOINED, null, false, null), JOINED, 0, null));
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member));
        given(pointRepository.balanceOf(30L)).willReturn(4_200L);
    }

    private static ShopOrder order(ShopOrderStatus status, String progress, long amount) {
        ShopOrder o = mock(ShopOrder.class);
        given(o.getStatus()).willReturn(status);
        given(o.getTotalAmount()).willReturn(amount);
        given(o.getIntake()).willReturn(com.greenlink.shopcore.domain.order.model.ShopOrderIntake.aiFlower());
        given(o.getProgress()).willReturn(progress == null ? OnurimProgress.NONE
            : new OnurimProgress(progress, null, null, NOW));
        return o;
    }

    @Test
    void 적립_예정은_결제됐고_아직_끝나지_않은_주문만_더한다() {
        List<ShopOrder> orders = List.of(
            order(ShopOrderStatus.PAID, null, 60_000),                 // 3,000
            order(ShopOrderStatus.ORDERED, "ACCEPTED", 50_000),        // 2,500
            order(ShopOrderStatus.ORDERED, "DELIVERED", 80_000),       // 적립 끝
            order(ShopOrderStatus.ORDERED, "CANCELLED", 70_000),       // 취소
            order(ShopOrderStatus.ORDERED, "REJECTED", 20_000),        // 수주거절 중(재발주되면 다시 포함)
            order(ShopOrderStatus.ORDERED, "PENDING", 10_000),         // 500 (거절 후 재발주 포함)
            order(ShopOrderStatus.ORDER_FAILED, null, 90_000),         // 발주 실패
            order(ShopOrderStatus.PAYMENT_PENDING, null, 40_000),      // 결제 전
            order(ShopOrderStatus.EXPIRED, null, 30_000));
        given(orderRepository.findRecentByCustomer(1L, 30L, 100)).willReturn(orders);

        CustomerToken token = new CustomerToken(30L, 1L, Instant.now());
        given(tokenResolver.resolve("ai-flower", token)).willReturn(member);
        PointSummary s = service.myPoints("ai-flower", token);

        assertThat(s.balance()).isEqualTo(4_200);
        assertThat(s.pending()).isEqualTo(6_000);
    }

    @Test
    void 내_포인트_내역은_지금_계정_가입_이후만_본다() {
        CustomerToken token = new CustomerToken(30L, 1L, Instant.now());
        given(tokenResolver.resolve("ai-flower", token)).willReturn(member);

        service.myPoints("ai-flower", token);

        verify(pointRepository).findRecent(1L, 30L, JOINED, 50);
    }

    @Test
    void 관리자_내역은_브랜드_접근을_확인하고_전체_내역을_본다() {
        service.history(ACTOR, 1L, 30L);

        verify(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 1L);
        verify(pointRepository).findRecent(1L, 30L, null, 100);
    }

    @Test
    void 다른_브랜드는_조회_조정하지_못한다() {
        doThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .when(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.adjust(ACTOR, 2L, 30L, 500, "지급"))
            .extracting("errorCode").isEqualTo(ShopErrorCode.BRAND_ACCESS_DENIED);
        verify(ledger, never()).adjust(any(), anyLong(), anyString(), any(), any(), any(), any());
    }

    @Test
    void 조정은_처리자_이름과_함께_원장에_넘긴다() {
        given(identityVerifier.getAccount(6L)).willThrow(new RuntimeException("down"));

        service.adjust(ACTOR, 1L, 30L, 500, "배송 지연 보상");

        verify(ledger).adjust(member, 500, "배송 지연 보상", 6L, null, 7L, NOW);
    }

    @Test
    void 없는_고객은_찾을_수_없다() {
        assertThatThrownBy(() -> service.history(ACTOR, 1L, 99L))
            .extracting("errorCode").isEqualTo(ShopErrorCode.CUSTOMER_NOT_FOUND);
    }
}

package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.service.ShopDashboardService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.ShopDashboard;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderSearch;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopDashboardServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 15, 30);
    private static final ManagementActor ACTOR = new ManagementActor(6L, 7L, ShopRole.BRAND_ADMIN);

    @Mock ShopOrderRepository orderRepository;
    @Mock BrandSaleSettingRepository saleSettingRepository;
    @Mock BrandAccessUseCase brandAccess;
    @Mock com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository ledgerRepository;
    ShopDashboardService service;

    @BeforeEach
    void setUp() {
        service = new ShopDashboardService(orderRepository, saleSettingRepository, brandAccess,
            Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE), ledgerRepository);
    }

    private static ShopOrderSearch by(ShopOrderStatus status, ShopOrderProgressFilter progress) {
        return new ShopOrderSearch(status, progress, null, NOW);
    }

    private static BrandSaleSetting product(Long salePrice, long onurimPrice) {
        return BrandSaleSetting.of(1L, 1L, 101L, 3L, salePrice, true, "가게", "상품", null, 0, null,
            onurimPrice, true, false, true, true, NOW);
    }

    @Test
    void 오늘_기준과_목록_필터와_같은_조건으로_센다() {
        LocalDateTime today = LocalDateTime.of(2026, 12, 5, 0, 0);
        given(orderRepository.countCreatedSince(1L, today)).willReturn(4L);
        given(ledgerRepository.sumSale(1L, today, today.plusDays(1))).willReturn(250000L);
        given(orderRepository.count(1L, by(ShopOrderStatus.ORDER_FAILED, null))).willReturn(1L);
        given(orderRepository.count(1L, by(null, ShopOrderProgressFilter.REJECTED_OR_CANCELLED))).willReturn(2L);
        given(orderRepository.count(1L, by(null, ShopOrderProgressFilter.DELAYED))).willReturn(3L);
        given(orderRepository.count(1L, by(ShopOrderStatus.PAYMENT_PENDING, null))).willReturn(5L);
        given(orderRepository.count(1L, by(null, ShopOrderProgressFilter.WAITING))).willReturn(6L);
        given(orderRepository.count(1L, by(null, ShopOrderProgressFilter.PREPARING))).willReturn(7L);
        given(saleSettingRepository.findAllByBrandId(1L)).willReturn(List.of(
            product(60000L, 50000), product(60000L, 60000), product(null, 50000)));
        given(orderRepository.search(1L, by(null, null), 0, 5)).willReturn(new ShopOrderPage(List.of(), 0, 0, 5));
        given(orderRepository.count(1L, com.greenlink.shopcore.domain.order.model.OrderSummary.todayDeliverySearch(NOW))).willReturn(8L);
        given(orderRepository.count(1L, com.greenlink.shopcore.domain.order.model.OrderSummary.notDispatchedSearch(NOW))).willReturn(9L);
        given(orderRepository.count(1L, com.greenlink.shopcore.domain.order.model.OrderSummary.attentionSearch(NOW))).willReturn(6L);
        given(orderRepository.countUnchecked(1L)).willReturn(2L);

        ShopDashboard d = service.summary(ACTOR, 1L);

        assertThat(d.todayOrders()).isEqualTo(4);
        assertThat(d.todayPaidAmount()).isEqualTo(250000);
        assertThat(d.attention()).isEqualTo(6);
        assertThat(d.paymentPending()).isEqualTo(5);
        assertThat(d.waiting()).isEqualTo(6);
        assertThat(d.preparing()).isEqualTo(7);
        assertThat(d.exposedProducts()).isEqualTo(1);
        assertThat(d.reverseMarginProducts()).isEqualTo(1);
        assertThat(d.recentOrders()).isEmpty();
        assertThat(d.work()).isEqualTo(new com.greenlink.shopcore.domain.order.model.OrderSummary(8, 2, 9, 6));
    }

    @Test
    void 접근할_수_없는_브랜드면_세지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.summary(ACTOR, 2L)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(orderRepository, saleSettingRepository);
    }
}

package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.service.ShopOrderManagementService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderSearch;
import com.greenlink.shopcore.domain.order.model.ShopOrderSort;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.application.order.dto.OrderListQuery;
import com.greenlink.shopcore.application.order.dto.OrderListResult;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ShopOrderManagementServiceTest {

    private static final ManagementActor ACTOR = new ManagementActor(6L, 7L, ShopRole.BRAND_ADMIN);

    @Mock ShopOrderRepository orderRepository;
    @Mock BrandAccessUseCase brandAccess;
    @Mock com.greenlink.shopcore.application.order.usecase.ShopOrderProgressUseCase progress;
    ShopOrderManagementService service;

    private static final java.time.LocalDateTime NOW = java.time.LocalDateTime.of(2026, 12, 5, 10, 0);

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        java.time.ZoneId zone = java.time.ZoneId.of("Asia/Seoul");
        service = new ShopOrderManagementService(orderRepository, brandAccess, progress,
            java.time.Clock.fixed(NOW.atZone(zone).toInstant(), zone));
    }

    @Test
    void 접근할_수_없는_브랜드면_목록을_조회하지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.list(ACTOR, 2L, null, 0, 20))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.BRAND_ACCESS_DENIED));
        verifyNoInteractions(orderRepository);
    }

    @Test
    void 접근할_수_없는_브랜드면_상세도_조회하지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.get(ACTOR, 2L, 5L)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void 목록은_접근_확인_후_브랜드와_필터로_조회한다() {
        ShopOrderPage page = new ShopOrderPage(List.of(), 0, 0, 20);
        ShopOrderSearch search = new ShopOrderSearch(ShopOrderStatus.ORDERED, ShopOrderProgressFilter.DELAYED, "홍", NOW);
        given(orderRepository.search(1L, search, 0, 20)).willReturn(page);
        given(orderRepository.sumAmount(1L, search)).willReturn(250000L);
        given(orderRepository.countUnchecked(1L)).willReturn(3L);

        OrderListResult r = service.list(ACTOR, 1L,
            OrderListQuery.of(ShopOrderStatus.ORDERED, ShopOrderProgressFilter.DELAYED, "홍"), 0, 20);
        assertThat(r.page()).isSameAs(page);
        assertThat(r.totalAmount()).isEqualTo(250000L);
        assertThat(r.uncheckedCount()).isEqualTo(3L);
        verify(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 요약은_목록과_같은_조건으로_센다() {
        java.time.LocalDate today = NOW.toLocalDate();
        given(orderRepository.count(1L, new ShopOrderSearch(null, null, null, NOW, ShopCustomerOrderStatus.RECEIVED, null,
            today, today, false, ShopOrderSort.RECENT))).willReturn(3L);
        given(orderRepository.count(1L, new ShopOrderSearch(ShopOrderStatus.NOT_DISPATCHED, null, null, NOW,
            ShopCustomerOrderStatus.RECEIVED, null, null, null, false, ShopOrderSort.RECENT))).willReturn(5L);
        given(orderRepository.count(1L, new ShopOrderSearch(null, ShopOrderProgressFilter.ATTENTION, null, NOW))).willReturn(2L);
        given(orderRepository.countUnchecked(1L)).willReturn(1L);

        assertThat(service.summary(ACTOR, 1L))
            .isEqualTo(new com.greenlink.shopcore.domain.order.model.OrderSummary(3, 1, 5, 2));
        verify(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 접근할_수_없는_브랜드면_요약도_세지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(6L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertThatThrownBy(() -> service.summary(ACTOR, 2L)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void 접수_보류_탭은_배송_가까운_순_나머지는_최신_접수순으로_조회한다() {
        given(orderRepository.search(any(), any(), anyInt(), anyInt())).willReturn(new ShopOrderPage(List.of(), 0, 0, 20));
        java.time.LocalDate d1 = java.time.LocalDate.of(2026, 12, 10);
        java.time.LocalDate d2 = java.time.LocalDate.of(2026, 12, 12);

        for (ShopCustomerOrderStatus tab : new ShopCustomerOrderStatus[]{ShopCustomerOrderStatus.RECEIVED,
            ShopCustomerOrderStatus.ON_HOLD, ShopCustomerOrderStatus.COMPLETED, ShopCustomerOrderStatus.CANCELLED, null}) {
            // 배송 기간을 거꾸로 넣어도 바로잡는다
            service.list(ACTOR, 1L, new OrderListQuery(null, null, "상주", tab, OrderChannel.PHONE, d2, d1, true), 0, 20);
            boolean working = tab == ShopCustomerOrderStatus.RECEIVED || tab == ShopCustomerOrderStatus.ON_HOLD;
            verify(orderRepository).search(1L, new ShopOrderSearch(null, null, "상주", NOW, tab, OrderChannel.PHONE, d1, d2,
                true, working ? ShopOrderSort.DELIVERY_SOON : ShopOrderSort.RECENT), 0, 20);
        }
    }

    @Test
    void 페이지_크기는_1에서_100으로_보정하고_음수_페이지는_0으로_보정한다() {
        given(orderRepository.search(any(), any(), anyInt(), anyInt())).willReturn(new ShopOrderPage(List.of(), 0, 0, 1));

        service.list(ACTOR, 1L, null, -3, 0);
        service.list(ACTOR, 1L, OrderListQuery.of(null, null, null), 2, 10_000);

        ShopOrderSearch none = new ShopOrderSearch(null, null, null, NOW);
        verify(orderRepository).search(1L, none, 0, 1);
        verify(orderRepository).search(1L, none, 2, 100);
    }

    @Test
    void 상세는_브랜드_안의_주문만_조회하고_다른_브랜드_주문이면_404이다() {
        ShopOrder order = mock(ShopOrder.class);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order));
        given(orderRepository.findByIdAndBrandId(5L, 9L)).willReturn(Optional.empty());

        assertThat(service.get(ACTOR, 1L, 5L)).isSameAs(order);
        assertThatThrownBy(() -> service.get(ACTOR, 9L, 5L))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
    }
}

package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.order.service.ShopOrderExpiryService;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderExpiryServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime PLACED = LocalDateTime.of(2026, 12, 2, 10, 0);

    @Mock ShopOrderRepository orderRepository;
    ShopOrderExpiryService service;
    LocalDateTime now;

    @BeforeEach
    void setUp() {
        now = PLACED.plusMinutes(31);
        service = new ShopOrderExpiryService(orderRepository, Clock.fixed(now.atZone(ZONE).toInstant(), ZONE), org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class));
    }

    private static ShopOrder order() {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 60000L, true, "가게", "상품", null, 0, null,
            50000, true, false, true, true, PLACED);
        return ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "김", "01099998888", "주소",
            null, PLACED.plusDays(1), null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null), List.of(ShopOrderItem.of(s, 1)), PLACED, 30);
    }

    @Test
    void 기한이_지난_결제대기_주문을_만료로_바꾸고_저장한다() {
        ShopOrder a = order();
        ShopOrder b = order();
        given(orderRepository.findPendingExpired(now)).willReturn(List.of(a, b));

        assertThat(service.expireOverdue()).isEqualTo(2);
        assertThat(a.getStatus()).isEqualTo(ShopOrderStatus.EXPIRED);
        assertThat(b.getStatus()).isEqualTo(ShopOrderStatus.EXPIRED);
        verify(orderRepository).save(a);
        verify(orderRepository).save(b);
    }

    @Test
    void 대상이_없으면_아무것도_저장하지_않는다() {
        given(orderRepository.findPendingExpired(now)).willReturn(List.of());

        assertThat(service.expireOverdue()).isZero();
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 조회_후_이미_만료된_주문은_건수에_세지_않고_저장하지_않는다() {
        ShopOrder done = order();
        done.expire(now);
        given(orderRepository.findPendingExpired(now)).willReturn(List.of(done));

        assertThat(service.expireOverdue()).isZero();
        verify(orderRepository, never()).save(any());
    }
}

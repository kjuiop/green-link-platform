package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.DeliveryPhoto;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.service.ShopOrderPhotoService;
import com.greenlink.shopcore.domain.auth.ShopRole;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 주문 상세 배송사진(#1123, T-011) */
@ExtendWith(MockitoExtension.class)
class ShopOrderPhotoServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 14, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock ShopOrderRepository orderRepository;
    @Mock OnurimOrderGateway gateway;
    @Mock BrandAccessUseCase brandAccess;
    ShopOrderPhotoService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderPhotoService(orderRepository, gateway, brandAccess);
    }

    private static ShopOrder order(boolean dispatched) {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 70000L, true, "가게", "근조화환", null, 0, null,
            53000, true, false, true, true, NOW);
        ShopOrder placed = ShopOrder.place(1L, 7L, "S-20261211-AAA111", new ShopOrderDetails("홍", "01012345678", "김",
            null, "주소", null, NOW.plusDays(1), null, null, "장례식장", "서울", "강남구", "FUNERAL", null),
            List.of(ShopOrderItem.of(s, 1)), NOW.minusMinutes(30), 30);
        ShopOrder o = ShopOrder.restore(5L, 0L, placed.getOrderNo(), 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            placed.getDetails(), placed.getTotalAmount(), placed.getExpiresAt(), placed.getCreatedAt(), placed.getItems());
        if (dispatched) {
            o.markPaid(NOW.minusMinutes(20));
            o.markOrdered(500L, "DF-500");
        }
        return o;
    }

    @Test
    void 발주한_주문의_사진을_현재_참조번호로_읽고_https_가_아닌_주소는_버린다() {
        ShopOrder o = order(true);
        o.withOnurimRef("S-20261211-AAA111-2");
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(gateway.photos("S-20261211-AAA111-2")).willReturn(List.of(
            new DeliveryPhoto(1L, "https://b.s3.amazonaws.com/orders/500/a.jpg", "SITE", true, NOW),
            new DeliveryPhoto(2L, "javascript:alert(1)", "STORE", false, NOW)));

        List<DeliveryPhoto> photos = service.deliveryPhotos(PARTNER, 1L, 5L);

        assertThat(photos).extracting(DeliveryPhoto::id).containsExactly(1L);
        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
    }

    @Test
    void 브랜드_접근이_없으면_거절하고_온우림을_부르지_않는다() {
        willThrow(new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND))
            .given(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 2L);

        assertThatThrownBy(() -> service.deliveryPhotos(PARTNER, 2L, 5L)).isInstanceOf(ShopBusinessException.class);
        verify(gateway, never()).photos(any());
    }

    @Test
    void 다른_브랜드_주문이면_404() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.deliveryPhotos(PARTNER, 1L, 5L))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        verify(gateway, never()).photos(any());
    }

    @Test
    void 온우림에_발주_전이면_빈_목록이고_온우림을_부르지_않는다() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order(false)));

        assertThat(service.deliveryPhotos(PARTNER, 1L, 5L)).isEmpty();
        verify(gateway, never()).photos(any());
    }

    @Test
    void 온우림_실패는_503_안내로_바꾼다() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order(true)));
        given(gateway.photos("S-20261211-AAA111")).willThrow(new OnurimOrderException(true, null, "timeout"));

        assertThatThrownBy(() -> service.deliveryPhotos(PARTNER, 1L, 5L))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_PHOTOS_UNAVAILABLE));
    }
}

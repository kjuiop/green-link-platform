package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.ShopOrderPhotoResult;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.photo.model.Photo;
import com.greenlink.core.domain.photo.model.PhotoType;
import com.greenlink.core.domain.photo.port.PhotoRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderPhotoServiceTest {

    @Mock ShopOrderLinkRepository linkRepository;
    @Mock OrderRepository orderRepository;
    @Mock PhotoRepository photoRepository;
    ShopOrderPhotoService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderPhotoService(linkRepository, orderRepository, photoRepository,
                new ShopOrderingCompanyAllowlist((companyId, feature) -> Long.valueOf(7L).equals(companyId)));
    }

    @Test
    void 배송사진을_올린_순서로_돌려준다() {
        Order order = mock(Order.class);
        given(order.getId()).willReturn(500L);
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 7L)));
        given(orderRepository.findById(500L)).willReturn(Optional.of(order));
        given(photoRepository.findAllByOrderId(500L)).willReturn(List.of(
                Photo.of(12L, 500L, "k2", "https://b/2.jpg", PhotoType.STORE, false, "2026-12-11 10:05"),
                Photo.of(11L, 500L, "k1", "https://b/1.jpg", PhotoType.SITE, true, "2026-12-11 10:00")));

        List<ShopOrderPhotoResult> result = service.getPhotos("shop-1");

        assertThat(result).extracting(ShopOrderPhotoResult::id).containsExactly(11L, 12L);
        assertThat(result.get(0).photoType()).isEqualTo("SITE");
        assertThat(result.get(0).sendToCustomer()).isTrue();
        assertThat(result.get(1).photoUrl()).isEqualTo("https://b/2.jpg");
    }

    @Test
    void 연동되지_않은_externalRef는_거절한다() {
        given(linkRepository.findByExternalRef("none")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getPhotos("none")).isInstanceOf(BusinessException.class);
        verify(photoRepository, never()).findAllByOrderId(any());
    }

    @Test
    void 허용되지_않은_발주사의_주문은_거절한다() {
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 99L)));

        assertThatThrownBy(() -> service.getPhotos("shop-1")).isInstanceOf(BusinessException.class);
        verify(photoRepository, never()).findAllByOrderId(any());
    }

    @Test
    void 삭제된_주문은_거절한다() {
        Order order = mock(Order.class);
        given(order.isDeleted()).willReturn(true);
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 7L)));
        given(orderRepository.findById(500L)).willReturn(Optional.of(order));

        assertThatThrownBy(() -> service.getPhotos("shop-1")).isInstanceOf(BusinessException.class);
        verify(photoRepository, never()).findAllByOrderId(any());
    }
}

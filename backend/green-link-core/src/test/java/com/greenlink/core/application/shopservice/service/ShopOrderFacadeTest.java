package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ShopOrderFacadeTest {

    @Mock ShopOrderWriter writer;
    @Mock ShopOrderLinkRepository linkRepository;
    @Mock OrderRepository orderRepository;
    @InjectMocks ShopOrderFacade facade;

    private PlaceShopOrderCommand command(Long orderingCompanyId) {
        return new PlaceShopOrderCommand("shop-1", orderingCompanyId, 1L,
                List.of(new PlaceShopOrderCommand.Item(10L, 1)), null, "서울특별시", "강남구",
                "2026-12-24", null, null, null, null, "주소", null, null, null, null, null,
                null, null, null, "주문자", "010", "받는분", "010", false, false, null, null, null, null);
    }

    private Order existingOrder() {
        Order order = mock(Order.class);
        given(order.getId()).willReturn(500L);
        given(order.getOrderNumber()).willReturn("DF-1");
        given(order.getStatus()).willReturn(OrderStatus.PENDING);
        given(order.getTotalAmount()).willReturn(53000L);
        return order;
    }

    @Test
    void 처음_보는_externalRef는_새로_발주한다() {
        PlaceShopOrderCommand cmd = command(7L);
        ShopOrderResult created = new ShopOrderResult(500L, "DF-1", "PENDING", 53000, false);
        given(linkRepository.findByExternalRef("shop-1")).willReturn(Optional.empty());
        given(writer.create(cmd)).willReturn(created);

        assertThat(facade.place(cmd)).isEqualTo(created);
    }

    @Test
    void 같은_externalRef로_재호출하면_기존_주문을_돌려주고_새로_만들지_않는다() {
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 7L)));
        Order order = existingOrder();
        given(orderRepository.findById(500L)).willReturn(Optional.of(order));

        ShopOrderResult result = facade.place(command(7L));

        assertThat(result.orderId()).isEqualTo(500L);
        assertThat(result.status()).isEqualTo("PENDING");
        assertThat(result.alreadyExisted()).isTrue();
        verify(writer, never()).create(any());
    }

    @Test
    void 동시_요청이_unique_제약에_걸리면_먼저_저장된_주문을_돌려준다() {
        PlaceShopOrderCommand cmd = command(7L);
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.empty())
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 7L)));
        given(writer.create(cmd)).willThrow(new DataIntegrityViolationException("duplicate"));
        Order order = existingOrder();
        given(orderRepository.findById(500L)).willReturn(Optional.of(order));

        ShopOrderResult result = facade.place(cmd);

        assertThat(result.alreadyExisted()).isTrue();
        verify(linkRepository, times(2)).findByExternalRef("shop-1");
    }

    @Test
    void 다른_원인의_무결성_오류는_그대로_전파한다() {
        PlaceShopOrderCommand cmd = command(7L);
        given(linkRepository.findByExternalRef("shop-1")).willReturn(Optional.empty());
        given(writer.create(cmd)).willThrow(new DataIntegrityViolationException("other"));

        assertThatThrownBy(() -> facade.place(cmd)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 다른_발주사로_이미_등록된_externalRef면_충돌로_거절한다() {
        given(linkRepository.findByExternalRef("shop-1"))
                .willReturn(Optional.of(ShopOrderLink.of(1L, "shop-1", 500L, 8L)));

        assertThatThrownBy(() -> facade.place(command(7L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ShopServiceErrorCode.EXTERNAL_REF_CONFLICT));
    }
}

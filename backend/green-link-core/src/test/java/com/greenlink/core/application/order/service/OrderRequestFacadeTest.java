package com.greenlink.core.application.order.service;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.IdempotentOrderResult;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.usecase.CreateOrderUseCase;
import com.greenlink.core.application.order.usecase.GetOrderUseCase;
import com.greenlink.core.domain.order.model.OrderRequestKey;
import com.greenlink.core.domain.order.port.OrderRequestKeyRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.order.OrderErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class OrderRequestFacadeTest {

    private static final String KEY = "6f1c2a9e-1111-4c2d-9b7a-abcdef012345";

    private final OrderRequestWriter writer = mock(OrderRequestWriter.class);
    private final CreateOrderUseCase createOrder = mock(CreateOrderUseCase.class);
    private final GetOrderUseCase getOrder = mock(GetOrderUseCase.class);
    private final OrderRequestKeyRepository keys = mock(OrderRequestKeyRepository.class);
    private OrderRequestFacade facade;

    private final CreateOrderCommand cmd = mock(CreateOrderCommand.class);
    private final OrderResult created = mock(OrderResult.class);
    private final OrderResult stored = mock(OrderResult.class);

    @BeforeEach
    void setUp() {
        facade = new OrderRequestFacade(writer, createOrder, getOrder, keys);
        given(cmd.orderingCompanyId()).willReturn(7L);
        given(getOrder.getOrder(100L)).willReturn(stored);
    }

    @Test
    void 처음_온_키는_주문을_만들고_키를_함께_저장한다() {
        given(keys.findByRequestKey(KEY)).willReturn(Optional.empty());
        given(writer.create(cmd, KEY)).willReturn(created);

        IdempotentOrderResult result = facade.create(cmd, KEY);

        assertThat(result.order()).isSameAs(created);
        assertThat(result.replayed()).isFalse();
    }

    @Test
    void 같은_키로_다시_오면_새로_만들지_않고_기존_주문을_돌려준다() {
        given(keys.findByRequestKey(KEY)).willReturn(Optional.of(OrderRequestKey.of(1L, KEY, 100L, 7L)));

        IdempotentOrderResult result = facade.create(cmd, KEY);

        assertThat(result.order()).isSameAs(stored);
        assertThat(result.replayed()).isTrue();
        verify(writer, never()).create(any(), anyString());
        verify(createOrder, never()).createOrder(any());
    }

    @Test
    void 동시에_온_같은_키는_unique_충돌_후_먼저_저장된_주문을_돌려준다() {
        given(keys.findByRequestKey(KEY))
                .willReturn(Optional.empty())
                .willReturn(Optional.of(OrderRequestKey.of(1L, KEY, 100L, 7L)));
        given(writer.create(cmd, KEY)).willThrow(new DataIntegrityViolationException("uk_order_request_keys_request_key"));

        IdempotentOrderResult result = facade.create(cmd, KEY);

        assertThat(result.order()).isSameAs(stored);
        assertThat(result.replayed()).isTrue();
    }

    @Test
    void 다른_발주사가_쓴_키면_거부한다() {
        given(keys.findByRequestKey(KEY)).willReturn(Optional.of(OrderRequestKey.of(1L, KEY, 100L, 8L)));

        assertThatThrownBy(() -> facade.create(cmd, KEY))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(OrderErrorCode.ORDER_REQUEST_KEY_CONFLICT);
        verify(getOrder, never()).getOrder(any());
    }

    @Test
    void 키가_없으면_기존처럼_바로_등록한다() {
        given(createOrder.createOrder(cmd)).willReturn(created);

        IdempotentOrderResult result = facade.create(cmd, null);

        assertThat(result.order()).isSameAs(created);
        verify(keys, never()).findByRequestKey(anyString());
    }

    @Test
    void 형식이_틀린_키는_거부한다() {
        assertThatThrownBy(() -> facade.create(cmd, "short"))
                .extracting("errorCode").isEqualTo(OrderErrorCode.ORDER_REQUEST_KEY_INVALID);
        assertThatThrownBy(() -> facade.create(cmd, "키에_한글은_안됨_12345"))
                .extracting("errorCode").isEqualTo(OrderErrorCode.ORDER_REQUEST_KEY_INVALID);
        verify(writer, never()).create(any(), anyString());
    }

    @Test
    void 고유키_저장은_주문_생성과_한_쓰기_트랜잭션() throws NoSuchMethodException {
        var tx = OrderRequestWriter.class.getMethod("create", CreateOrderCommand.class, String.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.readOnly()).isFalse();
    }
}

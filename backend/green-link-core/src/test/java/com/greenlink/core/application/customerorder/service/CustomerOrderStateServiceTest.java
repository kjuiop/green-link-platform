package com.greenlink.core.application.customerorder.service;

import com.greenlink.core.application.customerorder.dto.CustomerOrderResult;
import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.OrderSource;
import com.greenlink.core.application.order.usecase.CreateOrderUseCase;
import com.greenlink.core.domain.customerorder.model.CustomerOrder;
import com.greenlink.core.domain.customerorder.model.CustomerOrderStatus;
import com.greenlink.core.domain.customerorder.model.OrderChannel;
import com.greenlink.core.domain.customerorder.port.CustomerOrderRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.customerorder.CustomerOrderErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CustomerOrderStateServiceTest {

    @Mock CustomerOrderRepository orderRepository;
    @Mock CreateOrderUseCase createOrderUseCase;

    CustomerOrderStateService service;

    @BeforeEach
    void setUp() {
        service = new CustomerOrderStateService(orderRepository, createOrderUseCase);
    }

    private CustomerOrder order(CustomerOrderStatus status) {
        CustomerOrder.CoupangMeta meta = new CustomerOrder.CoupangMeta(1L, 100L, 200L, "ACCEPT", List.of(), "{}");
        return CustomerOrder.of(3L, 5L, OrderChannel.COUPANG, status, "a", "b", "c", "d", "e", "f", "g",
                1000, LocalDateTime.now(), null, null, LocalDateTime.now(), meta);
    }

    private OrderResult created() {
        return mock(OrderResult.class);
    }

    @Test
    void 승인하면_발주를_만들고_출처를_넘기며_APPROVED로_바뀐다() {
        CustomerOrder order = order(CustomerOrderStatus.PENDING);
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(order));
        OrderResult result = created();
        given(createOrderUseCase.createOrder(any(), any())).willReturn(result);
        AtomicLong factoryArg = new AtomicLong();

        OrderResult actual = service.approve(5L, 3L, 9L, companyId -> {
            factoryArg.set(companyId);
            return null;
        });

        assertThat(actual).isSameAs(result);
        assertThat(factoryArg.get()).isEqualTo(5L);
        ArgumentCaptor<OrderSource> source = ArgumentCaptor.forClass(OrderSource.class);
        verify(createOrderUseCase).createOrder(any(), source.capture());
        assertThat(source.getValue()).isEqualTo(new OrderSource(3L, 100L));
        assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.APPROVED);
        assertThat(order.getApprovedBy()).isEqualTo(9L);
        verify(orderRepository).save(order);
    }

    @Test
    void 보류_상태도_승인할_수_있다() {
        CustomerOrder order = order(CustomerOrderStatus.HELD);
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(order));
        given(createOrderUseCase.createOrder(any(), any())).willReturn(created());

        service.approve(5L, 3L, 9L, companyId -> null);

        assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.APPROVED);
    }

    @Test
    void 슈퍼관리자는_회사와_무관하게_승인할_수_있다() {
        CustomerOrder order = order(CustomerOrderStatus.PENDING);
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(order));
        given(createOrderUseCase.createOrder(any(), any())).willReturn(created());

        service.approve(null, 3L, 9L, companyId -> null);

        assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.APPROVED);
    }

    @Test
    void 이미_승인되었거나_취소된_주문은_발주를_만들지_않는다() {
        for (CustomerOrderStatus status : new CustomerOrderStatus[]{CustomerOrderStatus.APPROVED, CustomerOrderStatus.CANCELLED}) {
            given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(order(status)));

            assertThatThrownBy(() -> service.approve(5L, 3L, 9L, companyId -> null))
                    .isInstanceOf(BusinessException.class)
                    .extracting(e -> ((BusinessException) e).getErrorCode())
                    .isEqualTo(CustomerOrderErrorCode.INVALID_STATE_TRANSITION);
        }
        verify(createOrderUseCase, never()).createOrder(any(), any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 다른_회사_주문은_승인할_수_없다() {
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(order(CustomerOrderStatus.PENDING)));

        assertThatThrownBy(() -> service.approve(99L, 3L, 9L, companyId -> null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(CustomerOrderErrorCode.FORBIDDEN_COMPANY);
        verify(createOrderUseCase, never()).createOrder(any(), any());
    }

    @Test
    void 없는_주문은_승인할_수_없다() {
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(5L, 3L, 9L, companyId -> null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(CustomerOrderErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    void 발주_생성이_실패하면_고객주문은_저장되지_않는다() {
        CustomerOrder order = order(CustomerOrderStatus.PENDING);
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(order));
        given(createOrderUseCase.createOrder(any(), any())).willThrow(new IllegalStateException("fail"));

        assertThatThrownBy(() -> service.approve(5L, 3L, 9L, companyId -> null))
                .isInstanceOf(IllegalStateException.class);

        assertThat(order.getStatus()).isEqualTo(CustomerOrderStatus.PENDING);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void loadApprovable은_승인_불가_상태면_거부한다() {
        given(orderRepository.findById(3L, 5L)).willReturn(Optional.of(order(CustomerOrderStatus.APPROVED)));

        assertThatThrownBy(() -> service.loadApprovable(5L, 3L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void loadApprovable은_승인_가능한_주문을_돌려준다() {
        CustomerOrder order = order(CustomerOrderStatus.PENDING);
        given(orderRepository.findById(3L, 5L)).willReturn(Optional.of(order));

        assertThat(service.loadApprovable(5L, 3L)).isSameAs(order);
    }

    @Test
    void markCanceled는_대기_주문만_취소한다() {
        CustomerOrder pending = order(CustomerOrderStatus.PENDING);
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(pending));

        service.markCanceled(3L);

        assertThat(pending.getStatus()).isEqualTo(CustomerOrderStatus.CANCELLED);
        verify(orderRepository).save(pending);
    }

    @Test
    void markCanceled는_이미_승인된_주문은_건드리지_않는다() {
        CustomerOrder approved = order(CustomerOrderStatus.APPROVED);
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(approved));

        service.markCanceled(3L);

        assertThat(approved.getStatus()).isEqualTo(CustomerOrderStatus.APPROVED);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void hold와_release는_기존대로_동작한다() {
        CustomerOrder order = order(CustomerOrderStatus.PENDING);
        given(orderRepository.findByIdForUpdate(3L)).willReturn(Optional.of(order));
        given(orderRepository.save(order)).willReturn(order);

        CustomerOrderResult held = service.hold(5L, 3L);
        assertThat(held.status()).isEqualTo("HELD");

        CustomerOrderResult released = service.release(5L, 3L);
        assertThat(released.status()).isEqualTo("PENDING");
    }
}

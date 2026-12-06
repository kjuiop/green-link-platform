package com.greenlink.core.application.customerorder.service;

import com.greenlink.core.application.customerorder.dto.CustomerOrderResult;
import com.greenlink.core.application.customerorder.usecase.ProcessCustomerOrderUseCase;
import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.OrderSource;
import com.greenlink.core.application.order.usecase.CreateOrderUseCase;
import com.greenlink.core.domain.customerorder.model.CustomerOrder;
import com.greenlink.core.domain.customerorder.port.CustomerOrderRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.customerorder.CustomerOrderErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.function.LongFunction;

/** 고객 주문 상태 전이를 트랜잭션 단위로 처리한다. 외부 API 호출은 포함하지 않는다. */
@Service
public class CustomerOrderStateService implements ProcessCustomerOrderUseCase {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final CustomerOrderRepository orderRepository;
    private final CreateOrderUseCase createOrderUseCase;

    public CustomerOrderStateService(CustomerOrderRepository orderRepository,
                                     CreateOrderUseCase createOrderUseCase) {
        this.orderRepository = orderRepository;
        this.createOrderUseCase = createOrderUseCase;
    }

    @Transactional(readOnly = true)
    public CustomerOrder loadApprovable(Long callerCompanyId, Long id) {
        CustomerOrder order = orderRepository.findById(id, callerCompanyId)
                .orElseThrow(() -> new BusinessException(CustomerOrderErrorCode.ORDER_NOT_FOUND));
        checkAccess(callerCompanyId, order);
        if (!order.isApprovable()) {
            throw new BusinessException(CustomerOrderErrorCode.INVALID_STATE_TRANSITION);
        }
        return order;
    }

    /** 발주 생성 실패 시 전체 롤백되어 고객 주문은 원래 상태로 남는다. */
    @Transactional
    public OrderResult approve(Long callerCompanyId, Long id, Long adminId,
                               LongFunction<CreateOrderCommand> commandFactory) {
        CustomerOrder order = loadForUpdate(callerCompanyId, id);
        if (!order.isApprovable()) {
            throw new BusinessException(CustomerOrderErrorCode.INVALID_STATE_TRANSITION);
        }
        Long coupangOrderId = order.getCoupangMeta() != null ? order.getCoupangMeta().coupangOrderId() : null;
        OrderResult created = createOrderUseCase.createOrder(
                commandFactory.apply(order.getCompanyId()), new OrderSource(order.getId(), coupangOrderId));
        order.approve(adminId, LocalDateTime.now(KST));
        orderRepository.save(order);
        return created;
    }

    @Override
    @Transactional
    public CustomerOrderResult hold(Long callerCompanyId, Long id) {
        CustomerOrder order = loadForUpdate(callerCompanyId, id);
        order.hold();
        return CustomerOrderResult.from(orderRepository.save(order));
    }

    @Override
    @Transactional
    public CustomerOrderResult release(Long callerCompanyId, Long id) {
        CustomerOrder order = loadForUpdate(callerCompanyId, id);
        order.release();
        return CustomerOrderResult.from(orderRepository.save(order));
    }

    /** 외부 채널에서 취소된 주문을 정리한다. 이미 처리된 주문은 그대로 둔다. */
    @Transactional
    public void markCanceled(Long id) {
        CustomerOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(CustomerOrderErrorCode.ORDER_NOT_FOUND));
        if (order.isApprovable()) {
            order.markCancelled();
            orderRepository.save(order);
        }
    }

    private CustomerOrder loadForUpdate(Long callerCompanyId, Long id) {
        CustomerOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(CustomerOrderErrorCode.ORDER_NOT_FOUND));
        checkAccess(callerCompanyId, order);
        return order;
    }

    private void checkAccess(Long callerCompanyId, CustomerOrder order) {
        if (callerCompanyId != null && !callerCompanyId.equals(order.getCompanyId())) {
            throw new BusinessException(CustomerOrderErrorCode.FORBIDDEN_COMPANY);
        }
    }
}

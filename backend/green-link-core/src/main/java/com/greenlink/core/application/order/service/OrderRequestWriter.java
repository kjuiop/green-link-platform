package com.greenlink.core.application.order.service;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.usecase.CreateOrderUseCase;
import com.greenlink.core.domain.order.model.OrderRequestKey;
import com.greenlink.core.domain.order.port.OrderRequestKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문 생성과 고유키 저장을 한 트랜잭션으로 묶는다. 같은 키가 동시에 오면 unique 제약으로
 * 늦은 쪽 트랜잭션이 통째로(주문·포인트 포함) 롤백된다.
 */
@Service
public class OrderRequestWriter {

    private final CreateOrderUseCase createOrderUseCase;
    private final OrderRequestKeyRepository keyRepository;

    public OrderRequestWriter(CreateOrderUseCase createOrderUseCase, OrderRequestKeyRepository keyRepository) {
        this.createOrderUseCase = createOrderUseCase;
        this.keyRepository = keyRepository;
    }

    @Transactional
    public OrderResult create(CreateOrderCommand cmd, String requestKey) {
        OrderResult order = createOrderUseCase.createOrder(cmd);
        keyRepository.saveAndFlush(OrderRequestKey.create(requestKey, order.id(), order.orderingCompanyId()));
        return order;
    }
}

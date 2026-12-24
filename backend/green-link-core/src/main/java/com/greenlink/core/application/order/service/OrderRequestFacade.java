package com.greenlink.core.application.order.service;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.IdempotentOrderResult;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.usecase.CreateOrderIdempotentlyUseCase;
import com.greenlink.core.application.order.usecase.CreateOrderUseCase;
import com.greenlink.core.application.order.usecase.GetOrderUseCase;
import com.greenlink.core.domain.order.model.OrderRequestKey;
import com.greenlink.core.domain.order.port.OrderRequestKeyRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.order.OrderErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 발주 등록 고유키(Idempotency-Key) 처리. 트랜잭션 밖에서 기존 키를 확인하고,
 * 동시 요청이 unique 제약에 걸려 롤백되면 먼저 커밋된 주문을 다시 조회해 돌려준다.
 */
@Service
public class OrderRequestFacade implements CreateOrderIdempotentlyUseCase {

    private static final Pattern KEY_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{8,100}$");

    private final OrderRequestWriter writer;
    private final CreateOrderUseCase createOrderUseCase;
    private final GetOrderUseCase getOrderUseCase;
    private final OrderRequestKeyRepository keyRepository;

    public OrderRequestFacade(OrderRequestWriter writer, CreateOrderUseCase createOrderUseCase,
                              GetOrderUseCase getOrderUseCase, OrderRequestKeyRepository keyRepository) {
        this.writer = writer;
        this.createOrderUseCase = createOrderUseCase;
        this.getOrderUseCase = getOrderUseCase;
        this.keyRepository = keyRepository;
    }

    @Override
    public IdempotentOrderResult create(CreateOrderCommand cmd, String requestKey) {
        if (requestKey == null) {
            return new IdempotentOrderResult(createOrderUseCase.createOrder(cmd), false);
        }
        if (!KEY_PATTERN.matcher(requestKey).matches()) {
            throw new BusinessException(OrderErrorCode.ORDER_REQUEST_KEY_INVALID);
        }
        return keyRepository.findByRequestKey(requestKey)
                .map(key -> existing(key, cmd))
                .orElseGet(() -> createNew(cmd, requestKey));
    }

    private IdempotentOrderResult createNew(CreateOrderCommand cmd, String requestKey) {
        try {
            return new IdempotentOrderResult(writer.create(cmd, requestKey), false);
        } catch (DataIntegrityViolationException e) {
            return keyRepository.findByRequestKey(requestKey)
                    .map(key -> existing(key, cmd))
                    .orElseThrow(() -> e);
        }
    }

    private IdempotentOrderResult existing(OrderRequestKey key, CreateOrderCommand cmd) {
        if (!Objects.equals(key.getOrderingCompanyId(), cmd.orderingCompanyId())) {
            throw new BusinessException(OrderErrorCode.ORDER_REQUEST_KEY_CONFLICT);
        }
        OrderResult order = getOrderUseCase.getOrder(key.getOrderId());
        return new IdempotentOrderResult(order, true);
    }
}

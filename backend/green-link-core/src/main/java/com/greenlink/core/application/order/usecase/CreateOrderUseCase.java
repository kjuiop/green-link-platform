package com.greenlink.core.application.order.usecase;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.OrderSource;

public interface CreateOrderUseCase {

    default OrderResult createOrder(CreateOrderCommand cmd) {
        return createOrder(cmd, null);
    }

    OrderResult createOrder(CreateOrderCommand cmd, OrderSource source);
}

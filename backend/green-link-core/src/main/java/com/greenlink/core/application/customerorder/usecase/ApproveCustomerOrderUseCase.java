package com.greenlink.core.application.customerorder.usecase;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderResult;

import java.util.function.LongFunction;

public interface ApproveCustomerOrderUseCase {

    /** commandFactory: 고객 주문의 발주사 ID를 받아 발주 생성 명령을 만든다. */
    OrderResult approve(Long callerCompanyId, Long id, LongFunction<CreateOrderCommand> commandFactory);
}

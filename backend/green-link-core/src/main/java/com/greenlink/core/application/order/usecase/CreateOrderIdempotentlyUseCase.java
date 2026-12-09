package com.greenlink.core.application.order.usecase;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.IdempotentOrderResult;

public interface CreateOrderIdempotentlyUseCase {

    /** requestKey 가 없으면 일반 발주 등록, 있으면 같은 키 재요청에 기존 주문을 돌려준다. */
    IdempotentOrderResult create(CreateOrderCommand cmd, String requestKey);
}

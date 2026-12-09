package com.greenlink.core.domain.order.port;

import com.greenlink.core.domain.order.model.OrderRequestKey;

import java.util.Optional;

public interface OrderRequestKeyRepository {
    Optional<OrderRequestKey> findByRequestKey(String requestKey);

    /** unique 제약 위반을 즉시 드러내기 위해 flush까지 수행한다. */
    OrderRequestKey saveAndFlush(OrderRequestKey key);
}

package com.greenlink.admin.adapter.out.persistence.order;

import com.greenlink.core.domain.order.model.OrderRequestKey;
import com.greenlink.core.domain.order.port.OrderRequestKeyRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class OrderRequestKeyRepositoryAdapter implements OrderRequestKeyRepository {

    private final OrderRequestKeyJpaRepository jpaRepository;

    public OrderRequestKeyRepositoryAdapter(OrderRequestKeyJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<OrderRequestKey> findByRequestKey(String requestKey) {
        return jpaRepository.findByRequestKey(requestKey).map(OrderRequestKeyJpaEntity::toDomain);
    }

    @Override
    public OrderRequestKey saveAndFlush(OrderRequestKey key) {
        return jpaRepository.saveAndFlush(OrderRequestKeyJpaEntity.from(key)).toDomain();
    }
}

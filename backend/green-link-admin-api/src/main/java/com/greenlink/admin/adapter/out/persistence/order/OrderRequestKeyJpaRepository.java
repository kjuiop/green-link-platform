package com.greenlink.admin.adapter.out.persistence.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderRequestKeyJpaRepository extends JpaRepository<OrderRequestKeyJpaEntity, Long> {
    Optional<OrderRequestKeyJpaEntity> findByRequestKey(String requestKey);
}

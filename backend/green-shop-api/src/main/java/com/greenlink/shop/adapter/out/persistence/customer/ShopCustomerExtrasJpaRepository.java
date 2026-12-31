package com.greenlink.shop.adapter.out.persistence.customer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

interface ShopCustomerExtrasJpaRepository extends JpaRepository<ShopCustomerExtrasJpaEntity, Long> {
    List<ShopCustomerExtrasJpaEntity> findAllByCustomerIdIn(Collection<Long> customerIds);
}

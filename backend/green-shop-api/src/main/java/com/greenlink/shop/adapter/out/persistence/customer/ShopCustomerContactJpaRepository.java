package com.greenlink.shop.adapter.out.persistence.customer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface ShopCustomerContactJpaRepository extends JpaRepository<ShopCustomerContactJpaEntity, Long> {

    List<ShopCustomerContactJpaEntity> findByBrandIdAndCustomerIdOrderByIdAsc(Long brandId, Long customerId);

    Optional<ShopCustomerContactJpaEntity> findByIdAndBrandIdAndCustomerId(Long id, Long brandId, Long customerId);

    long countByBrandIdAndCustomerId(Long brandId, Long customerId);
}

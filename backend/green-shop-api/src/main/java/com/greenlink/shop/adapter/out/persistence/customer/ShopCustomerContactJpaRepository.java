package com.greenlink.shop.adapter.out.persistence.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface ShopCustomerContactJpaRepository extends JpaRepository<ShopCustomerContactJpaEntity, Long> {

    List<ShopCustomerContactJpaEntity> findByBrandIdAndCustomerIdOrderByIdAsc(Long brandId, Long customerId);

    Optional<ShopCustomerContactJpaEntity> findByIdAndBrandIdAndCustomerId(Long id, Long brandId, Long customerId);

    long countByBrandIdAndCustomerId(Long brandId, Long customerId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ShopCustomerContactJpaEntity c set c.customerId = :to where c.brandId = :brandId and c.customerId = :from")
    int moveToCustomer(@Param("brandId") Long brandId, @Param("from") Long from, @Param("to") Long to);
}

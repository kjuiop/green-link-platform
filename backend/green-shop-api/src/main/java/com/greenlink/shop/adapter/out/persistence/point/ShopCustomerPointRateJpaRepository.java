package com.greenlink.shop.adapter.out.persistence.point;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** #1207 */
interface ShopCustomerPointRateJpaRepository extends JpaRepository<ShopCustomerPointRateJpaEntity, Long> {
    Optional<ShopCustomerPointRateJpaEntity> findByBrandIdAndCustomerId(Long brandId, Long customerId);

    List<ShopCustomerPointRateJpaEntity> findAllByBrandIdAndCustomerIdIn(Long brandId, Collection<Long> customerIds);
}

package com.greenlink.shop.adapter.out.persistence.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

interface ShopCustomerSenderNameJpaRepository extends JpaRepository<ShopCustomerSenderNameJpaEntity, Long> {
    List<ShopCustomerSenderNameJpaEntity> findAllByCustomerIdInOrderByCustomerIdAscSortOrderAsc(Collection<Long> ids);

    @Modifying
    @Query("delete from ShopCustomerSenderNameJpaEntity s where s.customerId = :customerId")
    void deleteByCustomerId(@Param("customerId") Long customerId);
}

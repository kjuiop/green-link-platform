package com.greenlink.shop.adapter.out.persistence.point;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** #1207 */
interface ShopOrderPointLineJpaRepository extends JpaRepository<ShopOrderPointLineJpaEntity, Long> {
    List<ShopOrderPointLineJpaEntity> findAllByOrderIdOrderByLineNoAsc(Long orderId);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from ShopOrderPointLineJpaEntity l where l.orderId = :orderId")
    int deleteByOrderId(@Param("orderId") Long orderId);
}

package com.greenlink.shop.adapter.out.persistence.point;

import com.greenlink.shopcore.domain.point.model.PointTransactionType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

interface ShopPointTransactionJpaRepository extends JpaRepository<ShopPointTransactionJpaEntity, Long> {

    boolean existsByOrderIdAndType(Long orderId, PointTransactionType type);

    @Query("select t from ShopPointTransactionJpaEntity t where t.brandId = :brandId and t.customerId = :customerId"
        + " and (:since is null or t.createdAt >= :since) order by t.id desc")
    List<ShopPointTransactionJpaEntity> findRecent(@Param("brandId") Long brandId, @Param("customerId") Long customerId,
                                                   @Param("since") LocalDateTime since, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ShopPointTransactionJpaEntity t set t.customerId = :to"
        + " where t.brandId = :brandId and t.customerId = :from")
    int moveTransactions(@Param("brandId") Long brandId, @Param("from") Long from, @Param("to") Long to);

    /** 잔액(shop_customers.point_balance)은 엔티티로 쓰지 않으므로 native 로 읽고 바꾼다. */
    @Query(value = "select point_balance from shop_customers where id = :id", nativeQuery = true)
    Long balanceOf(@Param("id") Long customerId);

    @Modifying(flushAutomatically = true)
    @Query(value = "update shop_customers set point_balance = point_balance + :amount where id = :id",
        nativeQuery = true)
    int increase(@Param("id") Long customerId, @Param("amount") long amount);

    /** 잔액이 충분할 때만 줄인다(0행이면 부족). 동시 요청에도 음수가 되지 않는다. */
    @Modifying(flushAutomatically = true)
    @Query(value = "update shop_customers set point_balance = point_balance - :amount"
        + " where id = :id and point_balance >= :amount", nativeQuery = true)
    int decrease(@Param("id") Long customerId, @Param("amount") long amount);
}

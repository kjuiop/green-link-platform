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

    boolean existsByDedupKey(String dedupKey);

    @Query("select t from ShopPointTransactionJpaEntity t where t.brandId = :brandId and t.customerId = :customerId"
        + " and (:since is null or t.createdAt >= :since) order by t.id desc")
    List<ShopPointTransactionJpaEntity> findRecent(@Param("brandId") Long brandId, @Param("customerId") Long customerId,
                                                   @Param("since") LocalDateTime since, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ShopPointTransactionJpaEntity t set t.customerId = :to"
        + " where t.brandId = :brandId and t.customerId = :from")
    int moveTransactions(@Param("brandId") Long brandId, @Param("from") Long from, @Param("to") Long to);

    /**
     * 판매주문 적립(#1207) 고객별 순합계·줄 수 — 잠그며 읽는다(FOR UPDATE: 같은 주문을 동시에 맞추면 뒤 트랜잭션이 기다렸다 최신 값을 본다).
     * 결과: [customer_id, sum(amount), count(*)]
     */
    @Query(value = "select customer_id, coalesce(sum(amount), 0), count(*) from shop_point_transactions"
        + " where ref_order_id = :orderId group by customer_id for update", nativeQuery = true)
    List<Object[]> orderNetsForUpdate(@Param("orderId") Long orderId);

    /** 고객 누적(유형·증감별 합) — [type, positive(0/1), sum(amount)] */
    @Query(value = "select type, case when amount > 0 then 1 else 0 end as positive, coalesce(sum(amount), 0)"
        + " from shop_point_transactions where brand_id = :brandId and customer_id = :customerId"
        + " group by type, case when amount > 0 then 1 else 0 end", nativeQuery = true)
    List<Object[]> totalsByType(@Param("brandId") Long brandId, @Param("customerId") Long customerId);

    /** 주문별 순적립(#1207) — [ref_order_id, sum(amount)] */
    @Query("select t.refOrderId, coalesce(sum(t.amount), 0) from ShopPointTransactionJpaEntity t"
        + " where t.refOrderId in :orderIds group by t.refOrderId")
    List<Object[]> orderNets(@Param("orderIds") java.util.Collection<Long> orderIds);

    /** 목록 '보유 포인트' */
    @Query(value = "select id, point_balance from shop_customers where id in (:ids)", nativeQuery = true)
    List<Object[]> balancesOf(@Param("ids") java.util.Collection<Long> ids);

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

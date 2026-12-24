package com.greenlink.shop.adapter.out.persistence.deposit;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface ShopDepositJpaRepository extends JpaRepository<ShopDepositJpaEntity, Long> {

    String ACTIVE = "com.greenlink.shopcore.domain.deposit.model.DepositStatus.ACTIVE";

    Optional<ShopDepositJpaEntity> findByIdAndBrandId(Long id, Long brandId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from ShopDepositJpaEntity d where d.id = :id")
    Optional<ShopDepositJpaEntity> findByIdForUpdate(@Param("id") Long id);

    Page<ShopDepositJpaEntity> findByBrandIdAndReceivedOnGreaterThanEqualAndReceivedOnLessThan(
        Long brandId, LocalDate from, LocalDate to, Pageable pageable);

    @Query("select coalesce(sum(d.amount), 0) from ShopDepositJpaEntity d where d.brandId = :brandId"
        + " and d.status = " + ACTIVE + " and d.receivedOn >= :from and d.receivedOn < :to")
    long sumActiveAmount(@Param("brandId") Long brandId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** [orderId, 유효 배분 합] */
    @Query("select a.orderId, sum(a.amount) from ShopDepositAllocationJpaEntity a"
        + " where a.orderId in :ids and a.releasedAt is null and a.deposit.status = " + ACTIVE
        + " group by a.orderId")
    List<Object[]> sumAllocatedByOrder(@Param("ids") Collection<Long> orderIds);

    @Query("select a from ShopDepositAllocationJpaEntity a join fetch a.deposit where a.orderId = :orderId"
        + " order by a.id desc")
    List<ShopDepositAllocationJpaEntity> findAllocationsOfOrder(@Param("orderId") Long orderId);

    List<ShopDepositJpaEntity> findByBrandIdAndCustomerIdOrderByReceivedOnAscIdAsc(Long brandId, Long customerId);

    /** 정상 입금별 미배분(입금액 − 유효 배분 − 유효 환불), 고객 있는 것만(#1119) */
    String UNALLOCATED = "select d.id as deposit_id, d.customer_id as customer_id,"
        + " d.amount - coalesce(a.alloc, 0) - coalesce(r.refund, 0) as unallocated"
        + " from shop_deposits d"
        + " left join (select deposit_id, sum(amount) as alloc from shop_deposit_allocations"
        + "       where released_at is null group by deposit_id) a on a.deposit_id = d.id"
        + " left join (select deposit_id, sum(amount) as refund from shop_deposit_refunds"
        + "       where cancelled_at is null group by deposit_id) r on r.deposit_id = d.id"
        + " where d.brand_id = :brandId and d.status = 'ACTIVE' and d.customer_id is not null";

    /** [customer_id, 선수금] 잔액 큰 순 */
    @Query(value = "select u.customer_id, sum(u.unallocated) as balance from (" + UNALLOCATED + ") u"
        + " where u.unallocated > 0 group by u.customer_id order by balance desc, u.customer_id asc"
        + " limit :limit offset :offset", nativeQuery = true)
    List<Object[]> findPrepaid(@Param("brandId") Long brandId, @Param("limit") int limit, @Param("offset") long offset);

    /** [고객 수, 선수금 합] */
    @Query(value = "select count(distinct u.customer_id), coalesce(sum(u.unallocated), 0) from (" + UNALLOCATED + ") u"
        + " where u.unallocated > 0", nativeQuery = true)
    List<Object[]> sumPrepaid(@Param("brandId") Long brandId);

    @Query(value = "select coalesce(sum(u.unallocated), 0) from (" + UNALLOCATED + ") u"
        + " where u.unallocated > 0 and u.customer_id = :customerId", nativeQuery = true)
    long prepaidOf(@Param("brandId") Long brandId, @Param("customerId") Long customerId);

    /** 고객의 정상 입금 id 를 잠그며 고른다(id 순). 미배분 여부는 잠근 뒤 도메인에서 거른다 */
    @Query(value = "select d.id from shop_deposits d where d.brand_id = :brandId and d.customer_id = :customerId"
        + " and d.status = 'ACTIVE' order by d.id for update", nativeQuery = true)
    List<Long> lockActiveIdsOfCustomer(@Param("brandId") Long brandId, @Param("customerId") Long customerId);

    /** 미수 주문: 장부 매출 누적 − 유효 배분 > 0, AI flower 제외. customerId 0 = 전체(null 바인딩 타입 추론에 기대지 않게) */
    String RECEIVABLES = "select o.id as order_id, o.created_at as created_at, s.sale as sale,"
        + " coalesce(a.alloc, 0) as alloc"
        + " from shop_orders o"
        + " join (select order_id, sum(amount) as sale from shop_ledger_entries"
        + "       where brand_id = :brandId and kind = 'SALE' group by order_id) s on s.order_id = o.id"
        + " left join (select al.order_id, sum(al.amount) as alloc from shop_deposit_allocations al"
        + "       join shop_deposits d on d.id = al.deposit_id"
        + "       where d.brand_id = :brandId and d.status = 'ACTIVE' and al.released_at is null"
        + "       group by al.order_id) a on a.order_id = o.id"
        + " where o.brand_id = :brandId and o.channel <> 'AI_FLOWER'"
        + " and (:customerId = 0 or o.customer_id = :customerId)";

    /** [order_id, created_at, sale, alloc] 오래된 순 */
    @Query(value = "select r.order_id, r.created_at, r.sale, r.alloc from (" + RECEIVABLES + ") r"
        + " where r.sale - r.alloc > 0 order by r.created_at asc, r.order_id asc limit :limit offset :offset",
        nativeQuery = true)
    List<Object[]> findReceivables(@Param("brandId") Long brandId, @Param("customerId") Long customerId,
                                   @Param("limit") int limit, @Param("offset") long offset);

    /** [건수, 미수 합] */
    @Query(value = "select count(*), coalesce(sum(r.sale - r.alloc), 0) from (" + RECEIVABLES + ") r"
        + " where r.sale - r.alloc > 0", nativeQuery = true)
    List<Object[]> sumReceivables(@Param("brandId") Long brandId, @Param("customerId") Long customerId);
}

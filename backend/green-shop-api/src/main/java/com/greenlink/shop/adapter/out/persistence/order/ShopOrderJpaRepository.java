package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface ShopOrderJpaRepository extends JpaRepository<ShopOrderJpaEntity, Long>, JpaSpecificationExecutor<ShopOrderJpaEntity> {
    Optional<ShopOrderJpaEntity> findByIdAndBrandId(Long id, Long brandId);

    java.util.List<ShopOrderJpaEntity> findAllByBrandIdAndIdIn(Long brandId, java.util.Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrderJpaEntity o where o.id = :id")
    Optional<ShopOrderJpaEntity> findByIdForUpdate(@Param("id") Long id);
    Optional<ShopOrderJpaEntity> findByBrandIdAndOrderNo(Long brandId, String orderNo);

    Optional<ShopOrderJpaEntity> findByBrandIdAndIdempotencyKey(Long brandId, String idempotencyKey);
    boolean existsByBrandIdAndOrderNo(Long brandId, String orderNo);
    long countByBrandIdAndCreatedAtGreaterThanEqual(Long brandId, LocalDateTime from);
    @Query("select coalesce(sum(o.totalAmount), 0) from ShopOrderJpaEntity o"
        + " where o.brandId = :brandId and o.createdAt >= :from and o.status in :statuses")
    long sumAmountCreatedSince(@Param("brandId") Long brandId, @Param("from") LocalDateTime from,
                               @Param("statuses") Collection<ShopOrderStatus> statuses);
    /** [customerId, 건수, 금액 합] */
    @Query("select o.customerId, count(o), coalesce(sum(o.totalAmount), 0) from ShopOrderJpaEntity o"
        + " where o.customerId in :customerIds and o.status in :statuses group by o.customerId")
    List<Object[]> statsByCustomer(@Param("customerIds") Collection<Long> customerIds,
                                   @Param("statuses") Collection<ShopOrderStatus> statuses);
    List<ShopOrderJpaEntity> findByBrandIdAndCustomerIdOrderByCreatedAtDescIdDesc(Long brandId, Long customerId,
                                                                                org.springframework.data.domain.Pageable page);
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ShopOrderJpaEntity o set o.customerId = :to where o.brandId = :brandId and o.customerId = :from")
    int moveToCustomer(@Param("brandId") Long brandId, @Param("from") Long fromCustomerId, @Param("to") Long toCustomerId);
    List<ShopOrderJpaEntity> findTop500ByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAsc(ShopOrderStatus status, LocalDateTime now);
    List<ShopOrderJpaEntity> findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(ShopOrderStatus status,
                                                                                            LocalDateTime now,
                                                                                            org.springframework.data.domain.Pageable page);
}

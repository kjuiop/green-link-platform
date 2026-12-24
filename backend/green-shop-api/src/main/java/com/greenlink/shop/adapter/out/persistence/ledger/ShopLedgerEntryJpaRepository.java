package com.greenlink.shop.adapter.out.persistence.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

interface ShopLedgerEntryJpaRepository extends JpaRepository<ShopLedgerEntryJpaEntity, Long> {

    /** [orderId, 매출 합, 원가 합] */
    String SUMS = "select e.orderId,"
        + " coalesce(sum(case when e.kind = com.greenlink.shopcore.domain.ledger.model.LedgerKind.SALE then e.amount else 0 end), 0),"
        + " coalesce(sum(case when e.kind = com.greenlink.shopcore.domain.ledger.model.LedgerKind.COST then e.amount else 0 end), 0)"
        + " from ShopLedgerEntryJpaEntity e";

    @Query(SUMS + " where e.orderId in :ids group by e.orderId")
    List<Object[]> sumByOrderIds(@Param("ids") Collection<Long> orderIds);

    @Query(SUMS + " where e.brandId = :brandId and e.occurredAt >= :from and e.occurredAt < :to group by e.orderId")
    List<Object[]> sumByOrderBetween(@Param("brandId") Long brandId, @Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(e.amount), 0) from ShopLedgerEntryJpaEntity e where e.brandId = :brandId"
        + " and e.kind = com.greenlink.shopcore.domain.ledger.model.LedgerKind.SALE"
        + " and e.occurredAt >= :from and e.occurredAt < :to")
    long sumSale(@Param("brandId") Long brandId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select e from ShopLedgerEntryJpaEntity e, com.greenlink.shop.adapter.out.persistence.order.ShopOrderJpaEntity o"
        + " where o.id = e.orderId and e.brandId = :brandId and o.customerId = :customerId"
        + " and e.kind = com.greenlink.shopcore.domain.ledger.model.LedgerKind.SALE"
        + " and o.channel <> com.greenlink.shopcore.domain.order.model.OrderChannel.AI_FLOWER"
        + " order by e.occurredAt asc, e.id asc")
    List<ShopLedgerEntryJpaEntity> findCustomerSales(@Param("brandId") Long brandId, @Param("customerId") Long customerId);
}

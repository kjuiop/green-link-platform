package com.greenlink.shop.adapter.out.persistence.ledger;

import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
class ShopLedgerPersistenceAdapter implements ShopLedgerRepository {

    private final ShopLedgerEntryJpaRepository jpaRepository;

    ShopLedgerPersistenceAdapter(ShopLedgerEntryJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public void saveAll(List<LedgerEntry> entries) {
        jpaRepository.saveAll(entries.stream().map(ShopLedgerEntryJpaEntity::from).toList());
    }

    @Override
    public OrderLedger.Totals totalsOf(Long orderId) {
        return totalsOf(List.of(orderId)).getOrDefault(orderId, OrderLedger.Totals.ZERO);
    }

    @Override
    public Map<Long, OrderLedger.Totals> totalsOf(Collection<Long> orderIds) {
        return orderIds.isEmpty() ? Map.of() : toMap(jpaRepository.sumByOrderIds(orderIds));
    }

    @Override
    public Map<Long, OrderLedger.Totals> sumByOrder(Long brandId, LocalDateTime from, LocalDateTime to) {
        return toMap(jpaRepository.sumByOrderBetween(brandId, from, to));
    }

    @Override
    public long sumSale(Long brandId, LocalDateTime from, LocalDateTime to) {
        return jpaRepository.sumSale(brandId, from, to);
    }

    @Override
    public List<LedgerEntry> customerSales(Long brandId, Long customerId) {
        return jpaRepository.findCustomerSales(brandId, customerId).stream().map(ShopLedgerEntryJpaEntity::toDomain).toList();
    }

    private static Map<Long, OrderLedger.Totals> toMap(List<Object[]> rows) {
        Map<Long, OrderLedger.Totals> out = new LinkedHashMap<>();
        for (Object[] r : rows) {
            out.put((Long) r[0], new OrderLedger.Totals(((Number) r[1]).longValue(), ((Number) r[2]).longValue()));
        }
        return out;
    }
}

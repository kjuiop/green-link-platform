package com.greenlink.shopcore.domain.ledger.port;

import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ShopLedgerRepository {

    void saveAll(List<LedgerEntry> entries);

    /** 주문 누적 매출·원가 */
    OrderLedger.Totals totalsOf(Long orderId);

    Map<Long, OrderLedger.Totals> totalsOf(Collection<Long> orderIds);

    /** 기간 [from, to) 에 기록된 줄을 주문별로 합친 것 */
    Map<Long, OrderLedger.Totals> sumByOrder(Long brandId, LocalDateTime from, LocalDateTime to);

    /** 기간 [from, to) 에 기록된 매출 순액 */
    long sumSale(Long brandId, LocalDateTime from, LocalDateTime to);
}

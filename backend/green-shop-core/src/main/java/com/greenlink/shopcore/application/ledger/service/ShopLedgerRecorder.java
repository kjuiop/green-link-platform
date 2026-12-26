package com.greenlink.shopcore.application.ledger.service;

import com.greenlink.shopcore.application.point.service.OrderPointSync;

import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 주문을 저장한 뒤 장부를 맞춘다(#1111): 있어야 할 매출·원가와 지금까지 기록 합계의 차액만 쌓는다.
 * 주문 저장과 같은 트랜잭션에서만 부른다(MANDATORY) — 주문 저장이 롤백되면 장부 줄도 롤백.
 * 주문을 저장하는 곳은 모두 저장 직후 이걸 부른다(LedgerSyncCoverageTest 가 검사).
 */
@Component
public class ShopLedgerRecorder {

    private final ShopLedgerRepository ledgerRepository;
    private final OrderPointSync pointSync;
    private final Clock clock;

    public ShopLedgerRecorder(ShopLedgerRepository ledgerRepository, OrderPointSync pointSync, Clock clock) {
        this.ledgerRepository = ledgerRepository;
        this.pointSync = pointSync;
        this.clock = clock;
    }

    /** 기록 일시는 지금(매출월·원가월) */
    @Transactional(propagation = Propagation.MANDATORY)
    public void sync(ShopOrder saved) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (saved == null || saved.getId() == null) {
            return;
        }
        List<LedgerEntry> entries = OrderLedger.diff(saved, ledgerRepository.totalsOf(saved.getId()), now);
        if (!entries.isEmpty()) {
            ledgerRepository.saveAll(entries);
        }
        // 판매주문 포인트(#1207)도 같은 자리에서 맞춘다 — 주문 저장마다 불리는 곳(LedgerSyncCoverageTest)
        pointSync.afterOrderSaved(saved);
    }
}

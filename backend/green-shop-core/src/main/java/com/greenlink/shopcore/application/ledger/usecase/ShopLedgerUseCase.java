package com.greenlink.shopcore.application.ledger.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.ledger.model.MonthlyLedger;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;

import java.time.YearMonth;

/** 장부 조회(#1111) */
public interface ShopLedgerUseCase {

    /** 한 달 매출·원가·이익과 주문별 행(최근 주문 먼저, page 0 부터) */
    MonthlyLedger monthly(ManagementActor actor, Long brandId, YearMonth month, int page, int size);

    /** 주문 누적 매출·원가 */
    OrderLedger.Totals orderTotals(ManagementActor actor, Long brandId, Long orderId);
}

package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.LedgerResponses;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.ledger.usecase.ShopLedgerUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/** 장부(#1111) — 매출·원가·이익 */
@RestController
public class ShopAdminLedgerController {

    private final ShopLedgerUseCase ledgerUseCase;
    private final Clock clock;

    public ShopAdminLedgerController(ShopLedgerUseCase ledgerUseCase, Clock clock) {
        this.ledgerUseCase = ledgerUseCase;
        this.clock = clock;
    }

    /** month: YYYY-MM, 없으면 이번 달 */
    @GetMapping("/api/brands/{brandId}/ledger/monthly")
    public LedgerResponses.Monthly monthly(@PathVariable Long brandId, @RequestParam(required = false) String month,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size,
                                           @AuthenticationPrincipal ShopPrincipal principal) {
        return LedgerResponses.Monthly.from(ledgerUseCase.monthly(principal.toActor(), brandId, parse(month), page, size));
    }

    @GetMapping("/api/brands/{brandId}/ledger/orders/{orderId}")
    public LedgerResponses.Totals order(@PathVariable Long brandId, @PathVariable Long orderId,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return LedgerResponses.Totals.from(ledgerUseCase.orderTotals(principal.toActor(), brandId, orderId));
    }

    private YearMonth parse(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.now(clock);
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new ShopBusinessException(ShopErrorCode.LEDGER_MONTH_INVALID);
        }
    }
}

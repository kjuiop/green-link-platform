package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.DepositRequests;
import com.greenlink.shop.adapter.in.web.dto.DepositResponses;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.deposit.usecase.ShopDepositUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/** 입금·배분·미수(#1113). 메뉴 API 패턴 /api/brands/*&#47;deposits/** 하나로 권한이 정해진다 */
@RestController
@RequestMapping("/api/brands/{brandId}/deposits")
public class ShopAdminDepositController {

    private final ShopDepositUseCase depositUseCase;
    private final Clock clock;

    public ShopAdminDepositController(ShopDepositUseCase depositUseCase, Clock clock) {
        this.depositUseCase = depositUseCase;
        this.clock = clock;
    }

    /** month: YYYY-MM(입금일 기준), 없으면 이번 달 */
    @GetMapping
    public DepositResponses.DepositList list(@PathVariable Long brandId, @RequestParam(required = false) String month,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "50") int size,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.DepositList.from(
            depositUseCase.monthly(principal.toActor(), brandId, parse(month), page, size));
    }

    @PostMapping
    public DepositResponses.Deposit register(@PathVariable Long brandId, @RequestBody DepositRequests.Register request,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(depositUseCase.register(principal.toActor(), brandId, request.toCommand()));
    }

    @GetMapping("/{depositId:\\d+}")
    public DepositResponses.Deposit get(@PathVariable Long brandId, @PathVariable Long depositId,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(depositUseCase.get(principal.toActor(), brandId, depositId));
    }

    @PostMapping("/{depositId:\\d+}/allocations")
    public DepositResponses.Deposit allocate(@PathVariable Long brandId, @PathVariable Long depositId,
                                             @RequestBody DepositRequests.Allocate request,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(
            depositUseCase.allocate(principal.toActor(), brandId, depositId, request.toLines()));
    }

    @PostMapping("/{depositId:\\d+}/allocations/{allocationId}/release")
    public DepositResponses.Deposit release(@PathVariable Long brandId, @PathVariable Long depositId,
                                            @PathVariable Long allocationId,
                                            @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(
            depositUseCase.release(principal.toActor(), brandId, depositId, allocationId));
    }

    @PostMapping("/{depositId:\\d+}/cancel")
    public DepositResponses.Deposit cancel(@PathVariable Long brandId, @PathVariable Long depositId,
                                           @RequestBody DepositRequests.Cancel request,
                                           @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(
            depositUseCase.cancel(principal.toActor(), brandId, depositId, request.reason()));
    }

    @GetMapping("/receivables")
    public DepositResponses.ReceivableList receivables(@PathVariable Long brandId,
                                                       @RequestParam(required = false) Long customerId,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "50") int size,
                                                       @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.ReceivableList.from(
            depositUseCase.receivables(principal.toActor(), brandId, customerId, page, size));
    }

    @GetMapping("/orders/{orderId}")
    public DepositResponses.OrderDeposit order(@PathVariable Long brandId, @PathVariable Long orderId,
                                               @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.OrderDeposit.from(depositUseCase.order(principal.toActor(), brandId, orderId));
    }

    @GetMapping("/customers/{customerId}/statement")
    public DepositResponses.Statement statement(@PathVariable Long brandId, @PathVariable Long customerId,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Statement.from(depositUseCase.customerStatement(principal.toActor(), brandId, customerId));
    }

    @PostMapping("/{depositId:\\d+}/refunds")
    public DepositResponses.Deposit refund(@PathVariable Long brandId, @PathVariable Long depositId,
                                           @RequestBody DepositRequests.Refund request,
                                           @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(
            depositUseCase.refund(principal.toActor(), brandId, depositId, request.toCommand()));
    }

    @PostMapping("/{depositId:\\d+}/refunds/{refundId}/cancel")
    public DepositResponses.Deposit cancelRefund(@PathVariable Long brandId, @PathVariable Long depositId,
                                                 @PathVariable Long refundId,
                                                 @RequestBody DepositRequests.Cancel request,
                                                 @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(
            depositUseCase.cancelRefund(principal.toActor(), brandId, depositId, refundId, request.reason()));
    }

    @PostMapping("/{depositId:\\d+}/customer")
    public DepositResponses.Deposit assignCustomer(@PathVariable Long brandId, @PathVariable Long depositId,
                                                   @RequestBody DepositRequests.AssignCustomer request,
                                                   @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.Deposit.from(
            depositUseCase.assignCustomer(principal.toActor(), brandId, depositId, request.customerId()));
    }

    @GetMapping("/prepaid")
    public DepositResponses.PrepaidList prepaid(@PathVariable Long brandId,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "50") int size,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return DepositResponses.PrepaidList.from(depositUseCase.prepaid(principal.toActor(), brandId, page, size));
    }

    /** 선수금 사용 후 바뀐 주문 입금 상태를 돌려준다 */
    @PostMapping("/orders/{orderId}/use-prepaid")
    public DepositResponses.OrderDeposit usePrepaid(@PathVariable Long brandId, @PathVariable Long orderId,
                                                    @RequestBody(required = false) DepositRequests.UsePrepaid request,
                                                    @AuthenticationPrincipal ShopPrincipal principal) {
        depositUseCase.usePrepaid(principal.toActor(), brandId, orderId, request == null ? null : request.amount());
        return DepositResponses.OrderDeposit.from(depositUseCase.order(principal.toActor(), brandId, orderId));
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

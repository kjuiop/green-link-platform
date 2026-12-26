package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.StatementResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.statement.usecase.ShopStatementUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

/** 월말 거래명세표(#1201). 입금·미수 메뉴(/api/brands/*&#47;deposits/**) 권한 — 월말 청구서와 같은 화면 */
@RestController
@RequestMapping("/api/brands/{brandId}/deposits")
public class ShopAdminStatementController {

    private final ShopStatementUseCase statementUseCase;

    public ShopAdminStatementController(ShopStatementUseCase statementUseCase) {
        this.statementUseCase = statementUseCase;
    }

    public record IssueRequest(@NotNull String month, @NotEmpty @Size(max = 500) List<Long> orderIds,
                               @Size(max = 100) String externalNo, @Size(max = 200) String memo) {}

    public record VoidRequest(@Size(max = 100) String reason) {}

    public record DeliveryRequest(boolean delivered) {}

    @GetMapping("/customers/{customerId}/statements")
    public StatementResponse list(@PathVariable Long brandId, @PathVariable Long customerId,
                                  @RequestParam String month, @AuthenticationPrincipal ShopPrincipal principal) {
        return StatementResponse.from(statementUseCase.list(principal.toActor(), brandId, customerId, month(month)));
    }

    @PostMapping("/customers/{customerId}/statements")
    public StatementResponse issue(@PathVariable Long brandId, @PathVariable Long customerId,
                                   @Valid @RequestBody IssueRequest request,
                                   @AuthenticationPrincipal ShopPrincipal principal) {
        return StatementResponse.from(statementUseCase.issue(principal.toActor(), brandId, customerId,
            month(request.month()), request.orderIds(), request.externalNo(), request.memo()));
    }

    @PostMapping("/statements/{statementId}/void")
    public StatementResponse voidStatement(@PathVariable Long brandId, @PathVariable Long statementId,
                                           @Valid @RequestBody VoidRequest request,
                                           @AuthenticationPrincipal ShopPrincipal principal) {
        return StatementResponse.from(statementUseCase.voidStatement(principal.toActor(), brandId, statementId,
            request.reason()));
    }

    @PostMapping("/statements/{statementId}/delivery")
    public StatementResponse delivery(@PathVariable Long brandId, @PathVariable Long statementId,
                                      @RequestBody DeliveryRequest request,
                                      @AuthenticationPrincipal ShopPrincipal principal) {
        return StatementResponse.from(statementUseCase.markDelivered(principal.toActor(), brandId, statementId,
            request.delivered()));
    }

    private static YearMonth month(String month) {
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            throw new ShopBusinessException(ShopErrorCode.INVOICE_MONTH_INVALID);
        }
    }
}

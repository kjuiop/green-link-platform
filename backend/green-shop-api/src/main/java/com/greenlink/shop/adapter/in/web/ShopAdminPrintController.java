package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.PrintLogResponse;
import com.greenlink.shop.adapter.in.web.dto.PrintRequest;
import com.greenlink.shop.adapter.in.web.dto.PrintResolveRequest;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.print.dto.PrintRequested;
import com.greenlink.shopcore.application.print.usecase.ShopPrintUseCase;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 주문 문서 출력 기록(#1125, 명세 8.3·T-027·T-034). 메뉴 권한은 주문 메뉴(/api/brands/*\/orders/**). */
@RestController
@RequestMapping("/api/brands/{brandId}/orders/{orderId}/prints")
public class ShopAdminPrintController {

    private final ShopPrintUseCase printUseCase;

    public ShopAdminPrintController(ShopPrintUseCase printUseCase) {
        this.printUseCase = printUseCase;
    }

    public record RequestedResponse(PrintLogResponse print, Long orderVersion) {}

    @PostMapping
    public RequestedResponse request(@PathVariable Long brandId, @PathVariable Long orderId,
                                     @Valid @RequestBody PrintRequest request,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        PrintRequested r = printUseCase.request(principal.toActor(), brandId, orderId, request.toCommand());
        return new RequestedResponse(view(r.print(), principal), r.orderVersion());
    }

    @PatchMapping("/{printId}")
    public PrintLogResponse resolve(@PathVariable Long brandId, @PathVariable Long orderId, @PathVariable Long printId,
                                    @Valid @RequestBody PrintResolveRequest request,
                                    @AuthenticationPrincipal ShopPrincipal principal) {
        return view(printUseCase.resolve(principal.toActor(), brandId, orderId, printId, request.printed()), principal);
    }

    @GetMapping
    public List<PrintLogResponse> history(@PathVariable Long brandId, @PathVariable Long orderId,
                                          @AuthenticationPrincipal ShopPrincipal principal) {
        return printUseCase.history(principal.toActor(), brandId, orderId).stream().map(p -> view(p, principal)).toList();
    }

    private static PrintLogResponse view(com.greenlink.shopcore.domain.print.model.PrintLog p, ShopPrincipal principal) {
        var actor = principal.toActor();
        return PrintLogResponse.from(p, actor.adminId(),
            actor.role() == com.greenlink.shopcore.domain.auth.ShopRole.SUPER_ADMIN);
    }
}

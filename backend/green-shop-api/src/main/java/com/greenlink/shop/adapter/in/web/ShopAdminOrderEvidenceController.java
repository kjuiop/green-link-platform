package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.OrderEvidenceResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase;
import com.greenlink.shopcore.domain.evidence.model.EvidenceType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 주문 증빙처리(#1200). 경로가 주문 관리(/api/brands/{brandId}/orders/**) 안이라 메뉴 API 권한도 주문 관리를 따른다 */
@RestController
@RequestMapping("/api/brands/{brandId}/orders/{orderId}/evidence")
public class ShopAdminOrderEvidenceController {

    private final ShopOrderEvidenceUseCase useCase;

    public ShopAdminOrderEvidenceController(ShopOrderEvidenceUseCase useCase) {
        this.useCase = useCase;
    }

    public record IssueRequest(@NotNull EvidenceType type, @Size(max = 100) String externalNo,
                               @Size(max = 200) String memo) {}

    public record ReasonRequest(@Size(max = 100) String reason) {}

    @GetMapping
    public OrderEvidenceResponse get(@PathVariable Long brandId, @PathVariable Long orderId,
                                     @AuthenticationPrincipal ShopPrincipal principal) {
        return OrderEvidenceResponse.from(useCase.get(principal.toActor(), brandId, orderId));
    }

    @PostMapping("/issue")
    public OrderEvidenceResponse issue(@PathVariable Long brandId, @PathVariable Long orderId,
                                       @Valid @RequestBody IssueRequest request,
                                       @AuthenticationPrincipal ShopPrincipal principal) {
        return OrderEvidenceResponse.from(useCase.markIssued(principal.toActor(), brandId, orderId, request.type(),
            request.externalNo(), request.memo()));
    }

    @PostMapping("/not-required")
    public OrderEvidenceResponse notRequired(@PathVariable Long brandId, @PathVariable Long orderId,
                                             @Valid @RequestBody ReasonRequest request,
                                             @AuthenticationPrincipal ShopPrincipal principal) {
        return OrderEvidenceResponse.from(useCase.markNotRequired(principal.toActor(), brandId, orderId,
            request.reason()));
    }

    @PostMapping("/revert")
    public OrderEvidenceResponse revert(@PathVariable Long brandId, @PathVariable Long orderId,
                                        @Valid @RequestBody ReasonRequest request,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return OrderEvidenceResponse.from(useCase.revert(principal.toActor(), brandId, orderId, request.reason()));
    }
}

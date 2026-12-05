package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AdminConversationListResponse;
import com.greenlink.shop.adapter.in.web.dto.AdminConversationResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.conversation.usecase.ConversationLogQueryUseCase;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 고객 관리 안의 상담 기록 — 그 고객 주문과 연결된 wreath 대화. 브랜드 접근 규칙은 고객 관리와 같다. */
@RestController
@RequestMapping("/api/brands/{brandId}/customers/{customerId}/conversations")
public class ShopAdminConversationController {

    private final ConversationLogQueryUseCase queryUseCase;

    public ShopAdminConversationController(ConversationLogQueryUseCase queryUseCase) {
        this.queryUseCase = queryUseCase;
    }

    @GetMapping
    public AdminConversationListResponse list(@PathVariable Long brandId, @PathVariable Long customerId,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size,
                                              @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminConversationListResponse.from(
            queryUseCase.listForCustomer(principal.toActor(), brandId, customerId, page, size));
    }

    @GetMapping("/{conversationId}")
    public AdminConversationResponse get(@PathVariable Long brandId, @PathVariable Long customerId,
                                         @PathVariable String conversationId,
                                         @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminConversationResponse.from(conversationId,
            queryUseCase.getForCustomer(principal.toActor(), brandId, customerId, conversationId));
    }
}

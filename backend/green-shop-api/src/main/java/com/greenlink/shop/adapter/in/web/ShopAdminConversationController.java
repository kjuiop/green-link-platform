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

/** 상담 기록(wreath 고객 대화) — 슈퍼·파트너·브랜드 관리자 공용, 브랜드 접근 규칙은 주문·고객 관리와 같다. */
@RestController
@RequestMapping("/api/brands/{brandId}/conversations")
public class ShopAdminConversationController {

    private final ConversationLogQueryUseCase queryUseCase;

    public ShopAdminConversationController(ConversationLogQueryUseCase queryUseCase) {
        this.queryUseCase = queryUseCase;
    }

    @GetMapping
    public AdminConversationListResponse list(@PathVariable Long brandId,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Long customerId,
                                              @RequestParam(defaultValue = "false") boolean problemsOnly,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size,
                                              @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminConversationListResponse.from(
            queryUseCase.list(principal.toActor(), brandId, keyword, customerId, problemsOnly, page, size));
    }

    @GetMapping("/{conversationId}")
    public AdminConversationResponse get(@PathVariable Long brandId, @PathVariable String conversationId,
                                         @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminConversationResponse.from(conversationId,
            queryUseCase.get(principal.toActor(), brandId, conversationId));
    }
}

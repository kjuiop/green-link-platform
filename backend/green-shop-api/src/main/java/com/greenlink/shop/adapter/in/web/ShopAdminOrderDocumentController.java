package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.OrderDocumentResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.document.usecase.ShopOrderDocumentUseCase;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 주문 거래명세표·간이영수증 내용(#1129). 주문 메뉴(/api/brands/*&#47;orders/**) 권한, 출력 기록은 /prints */
@RestController
@RequestMapping("/api/brands/{brandId}/orders/{orderId}/documents")
public class ShopAdminOrderDocumentController {

    private final ShopOrderDocumentUseCase documentUseCase;

    public ShopAdminOrderDocumentController(ShopOrderDocumentUseCase documentUseCase) {
        this.documentUseCase = documentUseCase;
    }

    @GetMapping("/statement")
    public OrderDocumentResponse statement(@PathVariable Long brandId, @PathVariable Long orderId,
                                           @AuthenticationPrincipal ShopPrincipal principal) {
        return OrderDocumentResponse.from(documentUseCase.statement(principal.toActor(), brandId, orderId));
    }

    @GetMapping("/simple-receipt")
    public OrderDocumentResponse simpleReceipt(@PathVariable Long brandId, @PathVariable Long orderId,
                                               @AuthenticationPrincipal ShopPrincipal principal) {
        return OrderDocumentResponse.from(documentUseCase.simpleReceipt(principal.toActor(), brandId, orderId));
    }
}

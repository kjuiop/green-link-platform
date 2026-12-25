package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.SenderSuggestionResponse;
import com.greenlink.shop.security.ShopCustomerPrincipal;
import com.greenlink.shopcore.application.customerauth.usecase.MemberSenderUseCase;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 쇼핑몰 회원 주문서의 보내는 분 추천(#1142). 회원 토큰 전용 — 본인 고객 것만 */
@RestController
public class ShopCustomerSenderController {

    private final MemberSenderUseCase senderUseCase;

    public ShopCustomerSenderController(MemberSenderUseCase senderUseCase) {
        this.senderUseCase = senderUseCase;
    }

    @GetMapping("/api/shop/brands/{slug}/customers/me/senders")
    public List<SenderSuggestionResponse> mySenders(@PathVariable String slug,
                                                    @AuthenticationPrincipal ShopCustomerPrincipal principal) {
        if (principal == null) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_UNAUTHORIZED);
        }
        return senderUseCase.mySenders(slug, principal.toToken()).stream().map(SenderSuggestionResponse::from).toList();
    }
}

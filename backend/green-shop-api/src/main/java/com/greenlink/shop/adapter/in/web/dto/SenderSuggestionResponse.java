package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.customer.model.SenderSuggestion;

/** 주문자(보내는 분) 추천 한 줄(#1142). phone 은 숫자만, source 는 CONTACT·ORDER */
public record SenderSuggestionResponse(String name, String phone, String source) {

    public static SenderSuggestionResponse from(SenderSuggestion s) {
        return new SenderSuggestionResponse(s.name(), s.phone(), s.source().name());
    }
}

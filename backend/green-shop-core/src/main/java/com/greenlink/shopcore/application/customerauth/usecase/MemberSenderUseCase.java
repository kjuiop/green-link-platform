package com.greenlink.shopcore.application.customerauth.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.domain.customer.model.SenderSuggestion;

import java.util.List;

/** 쇼핑몰 회원의 주문자(보내는 분) 추천 목록(#1142). 본인 고객 것만 */
public interface MemberSenderUseCase {
    /** 토큰이 경로 브랜드 회원이 아니면 CUSTOMER_UNAUTHORIZED */
    List<SenderSuggestion> mySenders(String slug, CustomerToken token);
}

package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.customer.service.CustomerSenderQuery;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.customerauth.usecase.MemberSenderUseCase;
import com.greenlink.shopcore.domain.customer.model.SenderSuggestion;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 회사 공용 계정으로 주문할 때 보내는 분 칸에 추천할 이름·번호(#1142).
 * 고객은 토큰으로만 정한다 — 요청 값으로 다른 고객을 고를 수 없다.
 */
@Service
public class MemberSenderService implements MemberSenderUseCase {

    private final CustomerTokenResolver tokenResolver;
    private final CustomerSenderQuery senderQuery;

    public MemberSenderService(CustomerTokenResolver tokenResolver, CustomerSenderQuery senderQuery) {
        this.tokenResolver = tokenResolver;
        this.senderQuery = senderQuery;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SenderSuggestion> mySenders(String slug, CustomerToken token) {
        ShopCustomer member = tokenResolver.resolve(slug, token);
        return senderQuery.forCustomer(member.getBrandId(), member.getId());
    }
}

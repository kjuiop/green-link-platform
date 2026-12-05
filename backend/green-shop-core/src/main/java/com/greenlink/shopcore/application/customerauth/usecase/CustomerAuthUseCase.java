package com.greenlink.shopcore.application.customerauth.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSignupCommand;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.util.List;

public interface CustomerAuthUseCase {
    CustomerSession signup(String slug, CustomerSignupCommand command, String clientKey);
    CustomerSession login(String slug, String loginId, String password, String clientKey);
    /** 토큰의 브랜드가 경로 브랜드와 다르거나 회원이 아니면 CUSTOMER_UNAUTHORIZED */
    CustomerMember me(String slug, Long customerId, Long tokenBrandId);
    List<ShopOrder> myOrders(String slug, Long customerId, Long tokenBrandId);
}

package com.greenlink.shopcore.application.customerauth.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerMember;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSession;
import com.greenlink.shopcore.application.customerauth.dto.CustomerSignupCommand;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.util.List;

public interface CustomerAuthUseCase {
    CustomerSession signup(String slug, CustomerSignupCommand command, String clientKey);
    CustomerSession login(String slug, String loginId, String password, String clientKey);
    /** 휴대폰 인증 토큰으로 비밀번호를 새로 정하고 아이디를 돌려준다 */
    String resetPassword(String slug, String phone, String verificationToken, String newPassword, String clientKey);
    /** 토큰의 브랜드가 경로 브랜드와 다르거나, 회원이 아니거나, 가입 전에 발급된 토큰이면 CUSTOMER_UNAUTHORIZED */
    CustomerMember me(String slug, CustomerToken token);
    List<ShopOrder> myOrders(String slug, CustomerToken token);
}

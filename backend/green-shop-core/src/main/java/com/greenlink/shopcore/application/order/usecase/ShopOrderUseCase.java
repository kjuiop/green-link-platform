package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.order.dto.PlaceOrderCommand;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

public interface ShopOrderUseCase {
    /** userKey: 접수 성공 시 그 사용자의 AI 호출 횟수를 비운다(null 이면 생략). */
    default ShopOrder place(String slug, PlaceOrderCommand command, String clientKey, String userKey) {
        return place(slug, command, clientKey, userKey, null);
    }

    /**
     * member: 로그인한 회원 토큰(없으면 null). 같은 브랜드 회원이면 보내는 분 번호와 상관없이 그 회원 주문이 된다.
     */
    ShopOrder place(String slug, PlaceOrderCommand command, String clientKey, String userKey, CustomerToken member);
    ShopOrder lookup(String slug, String orderNo, String phone, String clientKey);
}

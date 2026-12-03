package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.order.dto.PlaceOrderCommand;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

public interface ShopOrderUseCase {
    /** userKey: 접수 성공 시 그 사용자의 AI 호출 횟수를 비운다(null 이면 생략). */
    ShopOrder place(String slug, PlaceOrderCommand command, String clientKey, String userKey);
    ShopOrder lookup(String slug, String orderNo, String phone, String clientKey);
}

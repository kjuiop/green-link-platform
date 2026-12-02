package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.order.dto.PlaceOrderCommand;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

public interface ShopOrderUseCase {
    ShopOrder place(String slug, PlaceOrderCommand command, String clientKey);
    ShopOrder lookup(String slug, String orderNo, String phone, String clientKey);
}

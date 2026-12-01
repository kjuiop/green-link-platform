package com.greenlink.core.application.shopservice.usecase;

import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;

public interface PlaceShopOrderUseCase {
    ShopOrderResult place(PlaceShopOrderCommand cmd);
}

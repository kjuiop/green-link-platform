package com.greenlink.core.application.shopservice.usecase;

import com.greenlink.core.application.shopservice.dto.ShopOrderStatusResult;

public interface GetShopOrderStatusUseCase {
    ShopOrderStatusResult getStatus(String externalRef);
}

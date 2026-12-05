package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;

public interface ShopOrderManagementUseCase {
    ShopOrderPage list(ManagementActor actor, Long brandId, ShopOrderStatus status, ShopOrderProgressFilter progress,
                       String keyword, int page, int size);
    ShopOrder get(ManagementActor actor, Long brandId, Long orderId);
}

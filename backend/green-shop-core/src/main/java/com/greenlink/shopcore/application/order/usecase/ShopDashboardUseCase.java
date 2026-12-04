package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.order.model.ShopDashboard;

public interface ShopDashboardUseCase {

    ShopDashboard summary(ManagementActor actor, Long brandId);
}

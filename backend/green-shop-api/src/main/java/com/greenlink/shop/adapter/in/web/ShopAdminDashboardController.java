package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AdminDashboardResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.order.usecase.ShopDashboardUseCase;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDateTime;

@RestController
public class ShopAdminDashboardController {

    private final ShopDashboardUseCase dashboardUseCase;
    private final Clock clock;

    public ShopAdminDashboardController(ShopDashboardUseCase dashboardUseCase, Clock clock) {
        this.dashboardUseCase = dashboardUseCase;
        this.clock = clock;
    }

    @GetMapping("/api/brands/{brandId}/dashboard")
    public AdminDashboardResponse summary(@PathVariable Long brandId, @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminDashboardResponse.from(dashboardUseCase.summary(principal.toActor(), brandId), LocalDateTime.now(clock));
    }
}

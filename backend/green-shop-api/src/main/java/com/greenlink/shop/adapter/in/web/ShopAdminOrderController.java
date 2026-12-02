package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AdminOrderDetailResponse;
import com.greenlink.shop.adapter.in.web.dto.AdminOrderListResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.order.usecase.ShopOrderManagementUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/brands/{brandId}/orders")
public class ShopAdminOrderController {

    private final ShopOrderManagementUseCase managementUseCase;

    public ShopAdminOrderController(ShopOrderManagementUseCase managementUseCase) {
        this.managementUseCase = managementUseCase;
    }

    @GetMapping
    public AdminOrderListResponse list(@PathVariable Long brandId,
                                       @RequestParam(required = false) ShopOrderStatus status,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderListResponse.from(
            managementUseCase.list(principal.toActor(), brandId, status, keyword, page, size));
    }

    @GetMapping("/{orderId}")
    public AdminOrderDetailResponse get(@PathVariable Long brandId, @PathVariable Long orderId,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(managementUseCase.get(principal.toActor(), brandId, orderId));
    }
}

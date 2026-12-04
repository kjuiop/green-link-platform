package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.AdminOrderDetailResponse;
import com.greenlink.shop.adapter.in.web.dto.AdminOrderListResponse;
import com.greenlink.shop.security.ShopPrincipal;
import com.greenlink.shopcore.application.order.usecase.ShopOrderHandOffUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderManagementUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/brands/{brandId}/orders")
public class ShopAdminOrderController {

    private final ShopOrderManagementUseCase managementUseCase;
    private final ShopOrderHandOffUseCase handOffUseCase;
    private final Clock clock;

    public ShopAdminOrderController(ShopOrderManagementUseCase managementUseCase,
                                    ShopOrderHandOffUseCase handOffUseCase, Clock clock) {
        this.managementUseCase = managementUseCase;
        this.handOffUseCase = handOffUseCase;
        this.clock = clock;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    @GetMapping
    public AdminOrderListResponse list(@PathVariable Long brandId,
                                       @RequestParam(required = false) ShopOrderStatus status,
                                       @RequestParam(required = false) ShopOrderProgressFilter progress,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderListResponse.from(
            managementUseCase.list(principal.toActor(), brandId, status, progress, keyword, page, size), now());
    }

    @GetMapping("/{orderId}")
    public AdminOrderDetailResponse get(@PathVariable Long brandId, @PathVariable Long orderId,
                                        @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(managementUseCase.get(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }

    /** 결제 완료로 처리(테스트) → 바로 온우림 발주. 슈퍼관리자 + 개발 서버 설정일 때만. */
    @PostMapping("/{orderId}/test-payment")
    public AdminOrderDetailResponse testPayment(@PathVariable Long brandId, @PathVariable Long orderId,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(handOffUseCase.markPaidForTest(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }

    /** 발주 실패 → 온우림 발주 다시 시도. 슈퍼관리자만. */
    @PostMapping("/{orderId}/retry-onurim")
    public AdminOrderDetailResponse retryOnurim(@PathVariable Long brandId, @PathVariable Long orderId,
                                                @AuthenticationPrincipal ShopPrincipal principal) {
        return AdminOrderDetailResponse.from(handOffUseCase.retryFailed(principal.toActor(), brandId, orderId),
            handOffUseCase.testPaymentEnabled(), now());
    }
}

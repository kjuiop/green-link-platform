package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.usecase.ShopOrderManagementUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderProgressUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderSearch;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShopOrderManagementService implements ShopOrderManagementUseCase {

    private static final int MAX_SIZE = 100;

    private final ShopOrderRepository orderRepository;
    private final BrandAccessUseCase brandAccess;
    private final ShopOrderProgressUseCase progress;
    private final Clock clock;

    public ShopOrderManagementService(ShopOrderRepository orderRepository, BrandAccessUseCase brandAccess,
                                      ShopOrderProgressUseCase progress, Clock clock) {
        this.orderRepository = orderRepository;
        this.brandAccess = brandAccess;
        this.progress = progress;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ShopOrderPage list(ManagementActor actor, Long brandId, ShopOrderStatus status,
                              ShopOrderProgressFilter progressFilter, String keyword, int page, int size) {
        requireAccess(actor, brandId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        return orderRepository.search(brandId,
            new ShopOrderSearch(status, progressFilter, keyword, LocalDateTime.now(clock)), safePage, safeSize);
    }

    @Override
    public ShopOrder get(ManagementActor actor, Long brandId, Long orderId) {
        requireAccess(actor, brandId);
        ShopOrder found = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        // 트랜잭션 없음: 상세를 열 때 온우림 진행 상태를 가져온다(트랜잭션 밖 호출, 1분 안 재조회 없음, 실패는 마지막 상태)
        progress.refresh(found.getId());
        return orderRepository.findByIdAndBrandId(orderId, brandId).orElse(found);
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}

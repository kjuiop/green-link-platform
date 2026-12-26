package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.OrderListQuery;
import com.greenlink.shopcore.application.order.dto.OrderListResult;
import com.greenlink.shopcore.application.order.usecase.ShopOrderManagementUseCase;
import com.greenlink.shopcore.domain.order.model.OrderSummary;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderSort;
import com.greenlink.shopcore.application.order.usecase.ShopOrderProgressUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderSearch;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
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
    public OrderListResult list(ManagementActor actor, Long brandId, OrderListQuery q, int page, int size) {
        requireAccess(actor, brandId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        ShopOrderSearch search = toSearch(q == null ? OrderListQuery.of(null, null, null) : q, LocalDateTime.now(clock));
        ShopOrderPage found = orderRepository.search(brandId, search, safePage, safeSize);
        return new OrderListResult(found, orderRepository.sumAmount(brandId, search),
            orderRepository.countUnchecked(brandId));
    }

    /** 접수·보류 탭은 처리할 주문 — 배송이 급한 순. 전체·완료·취소는 최신 접수순 */
    static ShopOrderSearch toSearch(OrderListQuery q, LocalDateTime now) {
        boolean working = q.orderStatus() == ShopCustomerOrderStatus.RECEIVED
            || q.orderStatus() == ShopCustomerOrderStatus.ON_HOLD;
        LocalDate from = q.deliveryFrom();
        LocalDate to = q.deliveryTo();
        if (from != null && to != null && to.isBefore(from)) {
            LocalDate t = from;
            from = to;
            to = t;
        }
        return new ShopOrderSearch(q.status(), q.progress(), q.keyword(), now, q.orderStatus(), q.channel(), from, to,
            q.uncheckedOnly(), working ? ShopOrderSort.DELIVERY_SOON : ShopOrderSort.RECENT, q.evidencePendingOnly());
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

    @Override
    @Transactional(readOnly = true)
    public OrderSummary summary(ManagementActor actor, Long brandId) {
        requireAccess(actor, brandId);
        return OrderSummaryCounter.count(orderRepository, brandId, LocalDateTime.now(clock));
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }
}

package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.usecase.ShopDashboardUseCase;
import com.greenlink.shopcore.domain.order.model.ShopDashboard;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderSearch;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** 운영자 대시보드 요약. 숫자는 주문 목록 필터(#962)와 같은 조건으로 센다. */
@Service
public class ShopDashboardService implements ShopDashboardUseCase {

    static final int RECENT_SIZE = 5;
    /** 오늘 결제 금액에 넣는 상태(결제가 끝난 주문) */
    static final List<ShopOrderStatus> PAID_STATUSES = ShopOrderStatus.PAID_STATUSES;

    private final ShopOrderRepository orderRepository;
    private final BrandSaleSettingRepository saleSettingRepository;
    private final BrandAccessUseCase brandAccess;
    private final Clock clock;

    public ShopDashboardService(ShopOrderRepository orderRepository, BrandSaleSettingRepository saleSettingRepository,
                                BrandAccessUseCase brandAccess, Clock clock) {
        this.orderRepository = orderRepository;
        this.saleSettingRepository = saleSettingRepository;
        this.brandAccess = brandAccess;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ShopDashboard summary(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime today = now.toLocalDate().atStartOfDay();

        List<BrandSaleSetting> settings = saleSettingRepository.findAllByBrandId(brandId);
        return new ShopDashboard(
            orderRepository.countCreatedSince(brandId, today),
            orderRepository.sumAmountCreatedSince(brandId, today, PAID_STATUSES),
            count(brandId, ShopOrderStatus.ORDER_FAILED, null, now),
            count(brandId, null, ShopOrderProgressFilter.REJECTED_OR_CANCELLED, now),
            count(brandId, null, ShopOrderProgressFilter.DELAYED, now),
            count(brandId, ShopOrderStatus.PAYMENT_PENDING, null, now),
            count(brandId, null, ShopOrderProgressFilter.WAITING, now),
            count(brandId, null, ShopOrderProgressFilter.PREPARING, now),
            settings.stream().filter(BrandSaleSetting::isExposedToCustomer).count(),
            settings.stream().filter(BrandSaleSetting::isReverseMargin).count(),
            orderRepository.search(brandId, new ShopOrderSearch(null, null, null, now), 0, RECENT_SIZE).items(),
            OrderSummaryCounter.count(orderRepository, brandId, now));
    }

    private long count(Long brandId, ShopOrderStatus status, ShopOrderProgressFilter progress, LocalDateTime now) {
        return orderRepository.count(brandId, new ShopOrderSearch(status, progress, null, now));
    }
}

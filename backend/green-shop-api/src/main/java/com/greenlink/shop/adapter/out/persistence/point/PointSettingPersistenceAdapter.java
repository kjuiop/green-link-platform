package com.greenlink.shop.adapter.out.persistence.point;

import com.greenlink.shopcore.domain.point.model.OrderPointPlan;
import com.greenlink.shopcore.domain.point.model.ProductPointSetting;
import com.greenlink.shopcore.domain.point.port.OrderPointPlanRepository;
import com.greenlink.shopcore.domain.point.port.PointSettingRepository;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
class PointSettingPersistenceAdapter implements PointSettingRepository, OrderPointPlanRepository {

    private final ShopCustomerPointRateJpaRepository customerRates;
    private final ShopBrandPointRateJpaRepository brandRates;
    private final ShopOwnProductPointSettingJpaRepository productSettings;
    private final ShopOrderPointPlanJpaRepository plans;
    private final ShopOrderPointLineJpaRepository lines;
    private final Clock clock;

    PointSettingPersistenceAdapter(ShopCustomerPointRateJpaRepository customerRates,
                                   ShopBrandPointRateJpaRepository brandRates,
                                   ShopOwnProductPointSettingJpaRepository productSettings,
                                   ShopOrderPointPlanJpaRepository plans, ShopOrderPointLineJpaRepository lines,
                                   Clock clock) {
        this.customerRates = customerRates;
        this.brandRates = brandRates;
        this.productSettings = productSettings;
        this.plans = plans;
        this.lines = lines;
        this.clock = clock;
    }

    @Override
    public Integer customerRate(Long brandId, Long customerId) {
        return customerRates.findByBrandIdAndCustomerId(brandId, customerId)
            .map(ShopCustomerPointRateJpaEntity::getRateBp).orElse(null);
    }

    @Override
    public Map<Long, Integer> customerRates(Long brandId, Collection<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Integer> out = new HashMap<>();
        customerRates.findAllByBrandIdAndCustomerIdIn(brandId, customerIds).stream()
            .filter(e -> e.getRateBp() != null)
            .forEach(e -> out.put(e.getCustomerId(), e.getRateBp()));
        return out;
    }

    @Override
    public void saveCustomerRate(Long brandId, Long customerId, Integer rateBp, String adminName, LocalDateTime now) {
        ShopCustomerPointRateJpaEntity e = customerRates.findByBrandIdAndCustomerId(brandId, customerId)
            .orElseGet(() -> new ShopCustomerPointRateJpaEntity(brandId, customerId));
        e.change(rateBp, adminName, now);
        customerRates.saveAndFlush(e);
    }

    @Override
    public Integer brandRate(Long brandId) {
        return brandRates.findById(brandId).map(ShopBrandPointRateJpaEntity::getRateBp).orElse(null);
    }

    @Override
    public void saveBrandRate(Long brandId, Integer rateBp, String adminName, LocalDateTime now) {
        ShopBrandPointRateJpaEntity e = brandRates.findById(brandId).orElseGet(() -> new ShopBrandPointRateJpaEntity(brandId));
        e.change(rateBp, adminName, now);
        brandRates.saveAndFlush(e);
    }

    @Override
    public Map<Long, ProductPointSetting> productSettings(Long brandId, Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return productSettings.findAllByBrandIdAndProductIdIn(brandId, productIds).stream()
            .map(ShopOwnProductPointSettingJpaEntity::toDomain)
            .collect(Collectors.toMap(ProductPointSetting::productId, s -> s, (a, b) -> a));
    }

    @Override
    public void saveProductSetting(Long brandId, ProductPointSetting setting, LocalDateTime now) {
        ShopOwnProductPointSettingJpaEntity e = productSettings.findByBrandIdAndProductId(brandId, setting.productId())
            .orElseGet(() -> new ShopOwnProductPointSettingJpaEntity(brandId, setting.productId()));
        e.change(setting, now);
        productSettings.saveAndFlush(e);
    }

    @Override
    public Optional<OrderPointPlan> findByOrderId(Long orderId) {
        return plans.findByOrderId(orderId).map(p -> new OrderPointPlan(p.getOrderId(), p.getBrandId(),
            p.getCustomerId(), lines.findAllByOrderIdOrderByLineNoAsc(orderId).stream()
                .map(ShopOrderPointLineJpaEntity::toDomain).toList(), p.getExpectedPoints(), p.getSignature()));
    }

    @Override
    public Map<Long, Long> expectedByOrder(Collection<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Map.of();
        }
        return plans.findAllByOrderIdIn(orderIds).stream()
            .collect(Collectors.toMap(ShopOrderPointPlanJpaEntity::getOrderId,
                ShopOrderPointPlanJpaEntity::getExpectedPoints, (a, b) -> a));
    }

    /** 호출자 트랜잭션 안에서(줄은 지우고 다시 넣는다) */
    @Override
    public OrderPointPlan save(OrderPointPlan plan) {
        Objects.requireNonNull(plan.orderId());
        ShopOrderPointPlanJpaEntity e = plans.findByOrderId(plan.orderId())
            .orElseGet(() -> new ShopOrderPointPlanJpaEntity(plan.orderId(), plan.brandId()));
        e.change(plan.customerId(), plan.expectedPoints(), plan.signature(), LocalDateTime.now(clock));
        plans.save(e);
        lines.deleteByOrderId(plan.orderId());
        List<OrderPointPlan.Line> ls = plan.lines();
        for (int i = 0; i < ls.size(); i++) {
            lines.save(ShopOrderPointLineJpaEntity.of(plan.orderId(), i, ls.get(i)));
        }
        return plan;
    }
}

package com.greenlink.shopcore.application.point.service;

import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.point.dto.OrderPointView;
import com.greenlink.shopcore.application.point.usecase.ShopPointRateUseCase;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import com.greenlink.shopcore.domain.point.model.OrderPointPlan;
import com.greenlink.shopcore.domain.point.model.OrderPointPlanner;
import com.greenlink.shopcore.domain.point.model.PointRate;
import com.greenlink.shopcore.domain.point.model.ProductPointPolicy;
import com.greenlink.shopcore.domain.point.model.ProductPointSetting;
import com.greenlink.shopcore.domain.point.port.OrderPointPlanRepository;
import com.greenlink.shopcore.domain.point.port.PointSettingRepository;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 고객·상품 적립률(#1207). 처리자 이름(온우림 계정 조회)은 트랜잭션 밖에서 읽고 저장은 {@link ShopPointRateWriter}.
 * 적립률을 바꿔도 이미 저장한 주문 예상 포인트·적립은 그대로(소급 안 함) — 주문을 다시 저장할 때만 새 값으로 계산.
 */
@Service
public class ShopPointRateService implements ShopPointRateUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopPointRateService.class);

    private final BrandAccessUseCase brandAccess;
    private final ShopCustomerRepository customerRepository;
    private final OwnProductRepository productRepository;
    private final ShopOrderRepository orderRepository;
    private final PointSettingRepository settingRepository;
    private final OrderPointPlanRepository planRepository;
    private final ShopPointRepository pointRepository;
    private final IdentityVerifier identityVerifier;
    private final ShopPointRateWriter writer;
    private final Clock clock;

    @SuppressWarnings("java:S107")
    public ShopPointRateService(BrandAccessUseCase brandAccess, ShopCustomerRepository customerRepository,
                                OwnProductRepository productRepository, ShopOrderRepository orderRepository,
                                PointSettingRepository settingRepository, OrderPointPlanRepository planRepository,
                                ShopPointRepository pointRepository, IdentityVerifier identityVerifier,
                                ShopPointRateWriter writer, Clock clock) {
        this.brandAccess = brandAccess;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.settingRepository = settingRepository;
        this.planRepository = planRepository;
        this.pointRepository = pointRepository;
        this.identityVerifier = identityVerifier;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public void setCustomerRate(ManagementActor actor, Long brandId, Long customerId, BigDecimal percent) {
        access(actor, brandId);
        customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        Integer bp = PointRate.fromPercent(percent);
        Integer before = settingRepository.customerRate(brandId, customerId);
        if (Objects.equals(before, bp)) {
            return;
        }
        writer.saveCustomerRate(actor.companyId(), brandId, customerId, before, bp, adminName(actor.adminId()),
            LocalDateTime.now(clock));
    }

    @Override
    public ProductPointSetting setProductPolicy(ManagementActor actor, Long brandId, Long productId,
                                                ProductPointPolicy policy, BigDecimal percent) {
        access(actor, brandId);
        productRepository.findByIdAndBrandId(productId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_NOT_FOUND));
        ProductPointSetting next = ProductPointSetting.of(productId, policy, PointRate.fromPercent(percent));
        ProductPointSetting before = settingRepository.productSettings(brandId, List.of(productId)).get(productId);
        if (next.equals(before == null ? ProductPointSetting.defaultFor(productId) : before)) {
            return next;
        }
        writer.saveProductSetting(actor.companyId(), brandId, before, next, LocalDateTime.now(clock));
        return next;
    }

    @Override
    public Integer brandRate(ManagementActor actor, Long brandId) {
        access(actor, brandId);
        return settingRepository.brandRate(brandId);
    }

    @Override
    public void setBrandRate(ManagementActor actor, Long brandId, BigDecimal percent) {
        access(actor, brandId);
        Integer bp = PointRate.fromPercent(percent);
        Integer before = settingRepository.brandRate(brandId);
        if (Objects.equals(before, bp)) {
            return;
        }
        writer.saveBrandRate(actor.companyId(), brandId, before, bp, adminName(actor.adminId()), LocalDateTime.now(clock));
    }

    @Override
    public Map<Long, Integer> customerRates(Long brandId, Collection<Long> customerIds) {
        return settingRepository.customerRates(brandId, customerIds);
    }

    @Override
    public Map<Long, Long> balances(Collection<Long> customerIds) {
        return pointRepository.balancesOf(customerIds);
    }

    @Override
    public Map<Long, ProductPointSetting> productSettings(Long brandId, Collection<Long> productIds) {
        return settingRepository.productSettings(brandId, productIds);
    }

    @Override
    public OrderPointView orderPoints(ManagementActor actor, Long brandId, Long orderId) {
        access(actor, brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        boolean eligible = OrderPointSync.plannable(order);
        // 이번 기능 전에 저장한 주문은 스냅샷이 없다 — 지금 값으로 보여만 준다(다음 저장·입금 때 저장)
        OrderPointPlan plan = planRepository.findByOrderId(orderId).orElseGet(() -> compute(order, eligible));
        long earned = pointRepository.orderNets(List.of(orderId)).getOrDefault(orderId, 0L);
        boolean rateSet = order.getCustomerId() != null
            && (settingRepository.customerRate(brandId, order.getCustomerId()) != null
                || settingRepository.brandRate(brandId) != null);
        return new OrderPointView(plan, earned, eligible, rateSet);
    }

    @Override
    public OrderPointPlan preview(ManagementActor actor, Long brandId, Long customerId, List<PreviewLine> lines,
                                  long adjustmentAmount, Long orderId) {
        access(actor, brandId);
        Long customer = customerId == null ? null : customerRepository.findByIdAndBrandId(customerId, brandId)
            .map(c -> c.getId()).orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
        List<PreviewLine> src = lines == null ? List.of() : lines;
        List<String> keys = OrderPointPlanner.keys(src.stream().map(ShopPointRateService::rawKey).toList());
        java.util.ArrayList<OrderPointPlanner.Item> items = new java.util.ArrayList<>();
        for (int i = 0; i < src.size(); i++) {
            PreviewLine l = src.get(i);
            items.add(new OrderPointPlanner.Item(keys.get(i), l.name(), l.ownProductId(), Math.max(0, l.lineAmount())));
        }
        Map<String, OrderPointPlan.Line> kept = Map.of();
        if (orderId != null && pointRepository.orderNets(List.of(orderId)).getOrDefault(orderId, 0L) > 0) {
            kept = planRepository.findByOrderId(orderId)
                .filter(p -> brandId.equals(p.brandId()) && Objects.equals(p.customerId(), customer))
                .map(p -> p.lines().stream().collect(Collectors.toMap(OrderPointPlan.Line::key, Function.identity(),
                    (a, b) -> a)))
                .orElse(Map.of());
        }
        return plan(brandId, customer, items, adjustmentAmount, orderId, kept);
    }

    private OrderPointPlan compute(ShopOrder order, boolean eligible) {
        long adjustment = order.getIntake() == null ? 0 : order.getIntake().adjustmentAmount();
        return plan(order.getBrandId(), eligible ? order.getCustomerId() : null, OrderPointSync.items(order),
            adjustment, order.getId(), Map.of());
    }

    private OrderPointPlan plan(Long brandId, Long customerId, List<OrderPointPlanner.Item> items, long adjustment,
                                Long orderId, Map<String, OrderPointPlan.Line> kept) {
        Integer rate = customerId == null ? null : settingRepository.customerRate(brandId, customerId);
        Integer brandRate = customerId == null || rate != null ? null : settingRepository.brandRate(brandId);
        List<Long> productIds = items.stream().map(OrderPointPlanner.Item::ownProductId).filter(Objects::nonNull).toList();
        Map<Long, ProductPointSetting> products = productIds.isEmpty() ? Map.of()
            : settingRepository.productSettings(brandId, productIds);
        return OrderPointPlanner.plan(orderId, brandId, customerId, items, adjustment, rate, brandRate, products, kept);
    }

    /** 주문 줄 키와 같은 규칙(OrderPointSync.rawKey) */
    static String rawKey(PreviewLine l) {
        if (l.ownProductId() != null) {
            return "own:" + l.ownProductId();
        }
        if (l.saleSettingId() != null) {
            return "set:" + l.saleSettingId();
        }
        return "dir:" + (l.name() == null ? "" : l.name().trim()) + "|" + (l.spec() == null ? "" : l.spec().trim());
    }

    private void access(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }

    private String adminName(Long adminId) {
        if (adminId == null) {
            return null;
        }
        try {
            return identityVerifier.getAccounts(List.of(adminId)).stream().findFirst()
                .map(AccountProfile::name).orElse(null);
        } catch (RuntimeException e) {
            log.warn("적립률 변경 처리자 이름 조회 실패 — 이름 없이 기록: adminId={}, {}", adminId, e.getMessage());
            return null;
        }
    }
}

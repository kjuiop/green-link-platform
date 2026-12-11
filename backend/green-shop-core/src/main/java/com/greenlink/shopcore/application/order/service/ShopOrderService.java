package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.ai.port.AiUsageLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import com.greenlink.shopcore.application.customer.service.ShopCustomerRegistry;
import com.greenlink.shopcore.application.customerauth.dto.CustomerToken;
import com.greenlink.shopcore.application.order.dto.PlaceOrderCommand;
import com.greenlink.shopcore.application.order.usecase.ShopOrderProgressUseCase;
import com.greenlink.shopcore.application.order.usecase.ShopOrderUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ShopOrderService implements ShopOrderUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderService.class);
    private static final int ORDER_NO_RETRY = 3;

    private final ShopBrandRepository brandRepository;
    private final BrandSaleSettingRepository saleSettingRepository;
    private final ShopOrderRepository orderRepository;
    private final SignupRateLimiter rateLimiter;
    private final OrderNoGenerator orderNoGenerator;
    private final AiUsageLimiter aiUsageLimiter;
    private final Clock clock;
    private final long expiryMinutes;
    private final long minLeadHours;
    private final ShopOrderProgressUseCase progress;
    private final ShopCustomerRegistry customerRegistry;

    private final ShopLedgerRecorder ledger;

    public ShopOrderService(ShopBrandRepository brandRepository, BrandSaleSettingRepository saleSettingRepository,
                            ShopOrderRepository orderRepository, SignupRateLimiter rateLimiter,
                            OrderNoGenerator orderNoGenerator, AiUsageLimiter aiUsageLimiter, Clock clock,
                            @Value("${shop.order.expiry-minutes:30}") long expiryMinutes,
                            @Value("${shop.order.min-lead-hours:3}") long minLeadHours,
                            ShopOrderProgressUseCase progress, ShopCustomerRegistry customerRegistry,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.brandRepository = brandRepository;
        this.saleSettingRepository = saleSettingRepository;
        this.orderRepository = orderRepository;
        this.rateLimiter = rateLimiter;
        this.orderNoGenerator = orderNoGenerator;
        this.aiUsageLimiter = aiUsageLimiter;
        this.clock = clock;
        this.expiryMinutes = expiryMinutes;
        this.minLeadHours = minLeadHours;
        this.progress = progress;
        this.customerRegistry = customerRegistry;
    }

    /** 비회원 주문. default 메서드로 두면 같은 객체 안 호출이라 트랜잭션이 적용되지 않는다(#1053) → 여기서 연다 */
    @Override
    @Transactional
    public ShopOrder place(String slug, PlaceOrderCommand command, String clientKey, String userKey) {
        return place(slug, command, clientKey, userKey, null);
    }

    @Override
    @Transactional
    public ShopOrder place(String slug, PlaceOrderCommand command, String clientKey, String userKey, CustomerToken member) {
        acquire(Bucket.ORDER_CREATE, clientKey);
        ShopBrand brand = findBrand(slug);
        List<ShopOrderItem> items = buildItems(brand, command.items());
        LocalDateTime now = LocalDateTime.now(clock);
        // 꽃집 준비·배송 시간: 배송 일시는 지금부터 최소 minLeadHours 뒤(당일 임박 주문은 꽃집이 처음부터 지연)
        LocalDateTime deliveryAt = command.deliveryAt();
        if (deliveryAt == null || deliveryAt.isBefore(now.plusHours(minLeadHours))) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DELIVERY_AT_INVALID);
        }
        String orderNo = nextOrderNo(brand.getId(), now);
        ShopOrder order = ShopOrder.place(brand.getId(), brand.getCompanyId(), orderNo, command.toDetails(),
            items, now, expiryMinutes);
        Long memberId = member != null && member.customerId() != null && brand.getId().equals(member.brandId())
            ? customerRegistry.recordMemberOrder(brand.getId(), member.customerId(), toLocal(member.issuedAt()), now) : null;
        order.withCustomer(memberId != null ? memberId : recordCustomer(brand, order, now));
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        // 주문까지 온 고객은 AI 호출 횟수를 비운다. 토스 연동 시 결제 완료 시점으로 옮긴다(결제 전 주문으로 우회 방지).
        aiUsageLimiter.reset(userKey);
        return saved;
    }

    /** 트랜잭션 없음: 본인 확인 후 온우림 진행 상태를 가져와(트랜잭션 밖 호출) 다시 읽는다. */
    @Override
    public ShopOrder lookup(String slug, String orderNo, String phone, String clientKey) {
        acquire(Bucket.ORDER_LOOKUP, clientKey);
        ShopBrand brand = findBrand(slug);
        String normalizedNo = orderNo == null ? "" : orderNo.trim().toUpperCase(Locale.ROOT);
        ShopOrder found = orderRepository.findByBrandIdAndOrderNo(brand.getId(), normalizedNo)
            .filter(o -> o.matchesOrdererPhone(phone))
            // 직원이 접수한 주문(전화·문자 등)은 AI flower 고객 조회에 보이지 않는다
            .filter(o -> o.getIntake().channel() == com.greenlink.shopcore.domain.order.model.OrderChannel.AI_FLOWER)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_NOT_FOUND));
        if (!found.needsProgressRefresh(LocalDateTime.now(clock), java.time.Duration.ofMinutes(1))) {
            return found;
        }
        progress.refresh(found.getId());
        return orderRepository.findByBrandIdAndOrderNo(brand.getId(), normalizedNo).orElse(found);
    }

    private List<ShopOrderItem> buildItems(ShopBrand brand, List<PlaceOrderCommand.Line> lines) {
        if (lines == null || lines.isEmpty() || lines.size() > ShopOrder.MAX_ITEMS) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_ITEM_INVALID);
        }
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (PlaceOrderCommand.Line line : lines) {
            if (line == null || line.productId() == null || quantities.putIfAbsent(line.productId(), line.quantity()) != null) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_ITEM_INVALID);
            }
        }
        Map<Long, BrandSaleSetting> settings = new LinkedHashMap<>();
        saleSettingRepository.findAllByIdInAndBrandId(quantities.keySet(), brand.getId())
            .forEach(s -> settings.put(s.getId(), s));
        List<ShopOrderItem> items = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
            BrandSaleSetting setting = settings.get(e.getKey());
            if (setting == null || !setting.isExposedToCustomer()) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_PRODUCT_NOT_AVAILABLE);
            }
            items.add(ShopOrderItem.of(setting, e.getValue()));
        }
        return items;
    }

    /**
     * 주문 검증이 끝난 뒤 보내는 분 휴대폰으로 고객을 찾거나 비회원으로 만든다.
     * 같은 번호 동시 주문으로 먼저 만들어졌으면 한 번 더 찾는다. 그래도 안 되면 고객 없이 주문은 받는다.
     */
    private Long recordCustomer(ShopBrand brand, ShopOrder order, LocalDateTime now) {
        String phone = order.getDetails().ordererPhone();
        String name = order.getDetails().ordererName();
        try {
            return customerRegistry.recordOrder(brand.getId(), brand.getCompanyId(), phone, name, now);
        } catch (DataIntegrityViolationException first) {
            try {
                return customerRegistry.recordOrder(brand.getId(), brand.getCompanyId(), phone, name, now);
            } catch (RuntimeException e) {
                log.warn("주문 고객 연결 실패, 고객 없이 접수합니다: brandId={}, {}", brand.getId(), e.getMessage());
                return null;
            }
        }
    }

    private String nextOrderNo(Long brandId, LocalDateTime now) {
        for (int i = 0; i < ORDER_NO_RETRY; i++) {
            String candidate = orderNoGenerator.next(now.toLocalDate());
            if (!orderRepository.existsByBrandIdAndOrderNo(brandId, candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("주문번호를 생성하지 못했습니다.");
    }

    private ShopBrand findBrand(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        return brandRepository.findBySlug(normalized)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.BRAND_NOT_FOUND));
    }

    private void acquire(Bucket bucket, String clientKey) {
        if (!rateLimiter.tryAcquire(bucket, clientKey)) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_RATE_LIMITED);
        }
    }

    private LocalDateTime toLocal(java.time.Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, clock.getZone());
    }
}

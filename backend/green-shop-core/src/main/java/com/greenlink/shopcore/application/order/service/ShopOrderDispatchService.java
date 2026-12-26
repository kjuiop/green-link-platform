package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.usecase.ShopOrderDispatchUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.domain.vendorregion.model.RegionNames;
import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;
import com.greenlink.shopcore.domain.vendorregion.port.VendorRegionRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 직원 발주 확정(#1107). 온우림 호출이 있어 트랜잭션을 두지 않는다 — 확인·매핑은 읽기만 하고,
 * 온우림이 주문을 만든 뒤에 {@link ShopOrderDispatchWriter} 가 한 트랜잭션으로 기록한다.
 * 같은 주문번호(externalRef)는 온우림이 한 번만 만들어 실패 후 다시 눌러도, 두 사람이 같이 눌러도 온우림 주문은 하나다(T-013).
 */
@Service
public class ShopOrderDispatchService implements ShopOrderDispatchUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderDispatchService.class);

    /** 온우림 오류 코드 → shop 안내 */
    private static final Map<String, ShopErrorCode> ERRORS = Map.of(
        "POINT_001", ShopErrorCode.ORDER_DISPATCH_POINT,
        "SHOPSVC_001", ShopErrorCode.ORDER_DISPATCH_FEATURE_OFF,
        "SHOPSVC_002", ShopErrorCode.ORDER_DISPATCH_VENDOR,
        "SHOPSVC_003", ShopErrorCode.ORDER_DISPATCH_PRICE_CHANGED,
        "SHOPSVC_007", ShopErrorCode.ORDER_DISPATCH_VENDOR,
        "SHOPSVC_008", ShopErrorCode.ORDER_DISPATCH_VENDOR);

    private final ShopOrderRepository orderRepository;
    private final BrandSaleSettingRepository saleSettingRepository;
    private final VendorRegionRepository regionRepository;
    private final OnurimOrderGateway gateway;
    private final BrandAccessUseCase brandAccess;
    private final ShopOrderDispatchWriter writer;
    private final Clock clock;

    public ShopOrderDispatchService(ShopOrderRepository orderRepository,
                                    BrandSaleSettingRepository saleSettingRepository,
                                    VendorRegionRepository regionRepository, OnurimOrderGateway gateway,
                                    BrandAccessUseCase brandAccess, ShopOrderDispatchWriter writer, Clock clock) {
        this.orderRepository = orderRepository;
        this.saleSettingRepository = saleSettingRepository;
        this.regionRepository = regionRepository;
        this.gateway = gateway;
        this.brandAccess = brandAccess;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public DispatchOptions options(ManagementActor actor, Long brandId, Long orderId) {
        ShopOrder order = loadDispatchable(actor, brandId, orderId);
        List<String> missing = order.missingForDispatch();
        ShopOrderDetails d = order.getDetails();
        List<DispatchOptions.LiveSimilar> live = liveSimilar(order).stream().map(ShopOrderDispatchService::toLive).toList();
        if (RegionNames.normalizeSido(d.sido()).isEmpty()) {
            return new DispatchOptions(missing, List.of(), order.isOnurimCancelled(), live);
        }
        Map<Long, List<BrandSaleSetting>> byVendor = deliverableByVendor(brandId, d);
        List<DispatchOptions.Vendor> vendors = byVendor.values().stream()
            .map(products -> new DispatchOptions.Vendor(products.getFirst().getVendorCompanyId(),
                products.getFirst().getVendorName(),
                products.stream().map(p -> new DispatchOptions.Product(p.getId(), p.getOnurimProductId(), p.getName(),
                    p.getCategory(), p.getOnurimPrice())).toList()))
            .sorted(Comparator.comparing((DispatchOptions.Vendor v) -> v.name() == null ? "" : v.name())
                .thenComparing(DispatchOptions.Vendor::companyId))
            .toList();
        return new DispatchOptions(missing, vendors, order.isOnurimCancelled(), live);
    }

    @Override
    public ShopOrder dispatch(ManagementActor actor, Long brandId, Long orderId, DispatchCommand command) {
        ShopOrder order = loadDispatchable(actor, brandId, orderId);
        if (command == null || command.vendorCompanyId() == null || command.lines() == null) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
        }
        if (command.version() == null || !command.version().equals(order.getVersion())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_CONFLICT);
        }
        List<String> missing = order.missingForDispatch();
        if (!missing.isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_MISSING,
                "발주 전에 주문 정보를 채워 주세요: " + String.join(", ", missing));
        }
        List<SimilarOrders.Hit> live = liveSimilar(order);
        if (!live.isEmpty() && !command.similarAcknowledged()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_SIMILAR_LIVE);
        }
        List<ShopOrderItem> mapped = mapItems(brandId, order, command);
        String vendorName = mapped.getFirst().getVendorName();
        String ref = order.nextOnurimRef();
        String before = order.isOnurimCancelled() ? order.getHandOff().onurimOrderNumber() : null;
        String note = (before == null ? "" : " · 이전 발주 " + before + "(온우림 취소) 다시 발주")
            + (live.isEmpty() ? "" : " · 진행 중 비슷한 주문 확인: "
                + live.stream().map(h -> h.order().getOrderNo()).collect(Collectors.joining(", ")));
        OnurimOrderRequest request = OnurimOrderRequests.forStaff(order, ref, mapped);
        OnurimOrderGateway.Placed placed;
        try {
            placed = gateway.place(request);
        } catch (OnurimOrderException e) {
            throw translate(order, e);
        }
        log.info("shop.order.dispatch.ok orderNo={} onurimOrderNumber={}", order.getOrderNo(), placed.orderNumber());
        return writer.recordDispatched(brandId, orderId, order.getVersion(), ref, mapped, placed.orderId(),
                placed.orderNumber(), vendorName, note, LocalDateTime.now(clock))
            .orElseGet(() -> orderRepository.findByIdAndBrandId(orderId, brandId).orElse(order));
    }

    /** 줄마다 고른 온우림 상품: 모든 줄 한 번씩, 같은 브랜드 판매 설정, 판매 가능, 고른 수주사 것, 수주사가 배송 지역 안. */
    private List<ShopOrderItem> mapItems(Long brandId, ShopOrder order, DispatchCommand command) {
        Map<Long, Long> settingByItem = new HashMap<>();
        for (DispatchCommand.Line line : command.lines()) {
            if (line == null || line.itemId() == null || line.productSettingId() == null
                || settingByItem.put(line.itemId(), line.productSettingId()) != null) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
            }
        }
        Set<Long> itemIds = order.getItems().stream().map(ShopOrderItem::getId).collect(Collectors.toSet());
        if (!itemIds.equals(settingByItem.keySet())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
        }
        Map<Long, BrandSaleSetting> settings = saleSettingRepository
            .findAllByIdInAndBrandId(new HashSet<>(settingByItem.values()), brandId).stream()
            .collect(Collectors.toMap(BrandSaleSetting::getId, Function.identity()));
        for (BrandSaleSetting s : settings.values()) {
            if (!s.isSellable() || !Objects.equals(s.getVendorCompanyId(), command.vendorCompanyId())) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
            }
        }
        if (!deliversTo(command.vendorCompanyId(), order.getDetails())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
        }
        List<ShopOrderItem> mapped = new ArrayList<>();
        for (ShopOrderItem item : order.getItems()) {
            BrandSaleSetting product = settings.get(settingByItem.get(item.getId()));
            if (product == null) {
                throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_INVALID);
            }
            mapped.add(item.dispatchAs(product));
        }
        return mapped;
    }

    /** 브랜드의 판매 가능한 온우림 상품 중 배송 지역에 배송하는 수주사 것만, 수주사별로(상품 순서: 종류 → 정렬 → id). */
    private Map<Long, List<BrandSaleSetting>> deliverableByVendor(Long brandId, ShopOrderDetails d) {
        Map<Long, List<BrandSaleSetting>> byVendor = new LinkedHashMap<>();
        saleSettingRepository.findAllByBrandId(brandId).stream()
            .filter(s -> s.isSellable() && s.getVendorCompanyId() != null)
            .sorted(BrandSaleSetting.CUSTOMER_ORDER)
            .forEach(s -> byVendor.computeIfAbsent(s.getVendorCompanyId(), k -> new ArrayList<>()).add(s));
        if (byVendor.isEmpty()) {
            return byVendor;
        }
        Map<Long, List<VendorRegion>> regions = regionRepository.findByVendorCompanyIdIn(byVendor.keySet()).stream()
            .collect(Collectors.groupingBy(VendorRegion::vendorCompanyId));
        String sido = RegionNames.normalizeSido(d.sido());
        String sigungu = RegionNames.normalizeSigungu(sido, d.sigungu());
        byVendor.keySet().removeIf(v -> !RegionNames.matches(regions.getOrDefault(v, List.of()), sido, sigungu));
        return byVendor;
    }

    private boolean deliversTo(Long vendorCompanyId, ShopOrderDetails d) {
        String sido = RegionNames.normalizeSido(d.sido());
        String sigungu = RegionNames.normalizeSigungu(sido, d.sigungu());
        return RegionNames.matches(regionRepository.findByVendorCompanyIdIn(List.of(vendorCompanyId)), sido, sigungu);
    }

    /** 같은 브랜드에서 이미 발주돼 온우림에서 진행 중인(수락 대기·수락) 비슷한 주문 — 복사해 또 발주하는 중복 제작 위험(T-012) */
    private List<SimilarOrders.Hit> liveSimilar(ShopOrder order) {
        return SimilarOrders.find(orderRepository, order, o -> !o.getId().equals(order.getId())
            && o.getStatus() == com.greenlink.shopcore.domain.order.model.ShopOrderStatus.ORDERED
            && o.getProgress().isOpen());
    }

    private static DispatchOptions.LiveSimilar toLive(SimilarOrders.Hit hit) {
        var c = SimilarOrders.candidate(hit);
        ShopOrder o = hit.order();
        String vendor = o.getProgress().vendorName() != null ? o.getProgress().vendorName()
            : o.getItems().isEmpty() ? null : o.getItems().getFirst().getVendorName();
        return new DispatchOptions.LiveSimilar(o.getId(), o.getOrderNo(), o.getHandOff().onurimOrderNumber(), vendor,
            o.getProgress().status(), c.receiverName(), o.getDetails().deliveryPlace(), c.deliveryAt(),
            o.getIntake().timeType().name(), o.getIntake().deliveryTimeCustom(), c.itemSummary(), c.matched());
    }

    private ShopOrder loadDispatchable(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (!order.isDispatchable()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_DISPATCH_NOT_ALLOWED);
        }
        return order;
    }

    private static ShopBusinessException translate(ShopOrder order, OnurimOrderException e) {
        ShopErrorCode code = e.getCode() == null ? null : ERRORS.get(e.getCode());
        log.warn("shop.order.dispatch.failed orderNo={} retryable={} code={} reason={}", order.getOrderNo(),
            e.isRetryable(), e.getCode(), e.getMessage());
        return new ShopBusinessException(code == null ? ShopErrorCode.ORDER_DISPATCH_FAILED : code);
    }
}

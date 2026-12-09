package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.order.dto.OrderItemCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.UpdateOrderCommand;
import com.greenlink.core.application.order.service.OrderItemPricer;
import com.greenlink.core.application.order.usecase.UpdateOrderUseCase;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.application.shopservice.dto.ShopVendorCandidate;
import com.greenlink.core.application.shopservice.usecase.ReassignShopOrderUseCase;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderItem;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderItemRepository;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.port.ProductRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ShopOrderReassignService implements ReassignShopOrderUseCase {

    private final ShopOrderLinkRepository linkRepository;
    private final ShopOrderingCompanyAllowlist allowlist;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final ShopVendorResolver vendorResolver;
    private final OrderItemPricer pricer;
    private final UpdateOrderUseCase updateOrderUseCase;

    public ShopOrderReassignService(ShopOrderLinkRepository linkRepository, ShopOrderingCompanyAllowlist allowlist,
                                    OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                                    ProductRepository productRepository, ShopVendorResolver vendorResolver,
                                    OrderItemPricer pricer, UpdateOrderUseCase updateOrderUseCase) {
        this.linkRepository = linkRepository;
        this.allowlist = allowlist;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.vendorResolver = vendorResolver;
        this.pricer = pricer;
        this.updateOrderUseCase = updateOrderUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopVendorCandidate> candidates(String externalRef, String sido, String sigungu) {
        Order order = findOrder(externalRef, false);
        List<OrderItem> items = orderItemRepository.findAllByOrderId(order.getId());
        List<Long> baseIds = baseProductIds(order, items);
        if (baseIds == null) {
            return List.of();
        }
        // 기본 상품마다 그 기본 상품의 수주업체별 사용 중 상품
        Map<Long, Map<Long, Product>> byBaseThenCompany = new HashMap<>();
        for (Long baseId : baseIds.stream().distinct().toList()) {
            byBaseThenCompany.put(baseId, productRepository.findAllByBaseProductId(baseId).stream()
                .filter(p -> p.isEnabled() && !p.isDeleted() && p.getCompanyId() != null)
                .collect(Collectors.toMap(Product::getCompanyId, p -> p, (a, b) -> a.getId() < b.getId() ? a : b)));
        }
        List<Long> companyIds = byBaseThenCompany.values().stream().flatMap(m -> m.keySet().stream()).distinct()
            .filter(id -> !id.equals(order.getVendorCompanyId()))
            .filter(id -> baseIds.stream().allMatch(b -> byBaseThenCompany.get(b).containsKey(id)))
            .toList();
        return vendorResolver.findAvailable(companyIds).stream()
            .filter(v -> ShopVendorResolver.matchesRegion(v.regions(), sido, sigungu))
            .map(v -> {
                long total = total(order, price(v.company().getId(), items, baseIds, byBaseThenCompany));
                return new ShopVendorCandidate(v.company().getId(), v.company().getCompanyName(), total,
                    total - order.getTotalAmount());
            })
            .sorted(Comparator.comparingLong(ShopVendorCandidate::totalAmount)
                .thenComparing(ShopVendorCandidate::companyName))
            .toList();
    }

    @Override
    @Transactional
    public ShopOrderResult reassign(String externalRef, Long vendorCompanyId, long expectedTotalAmount,
                                    String sido, String sigungu) {
        Order order = findOrder(externalRef, true);
        if (order.getStatus() != OrderStatus.REJECTED) {
            throw new BusinessException(ShopServiceErrorCode.ORDER_NOT_REJECTED);
        }
        if (Objects.equals(order.getVendorCompanyId(), vendorCompanyId)) {
            throw new BusinessException(ShopServiceErrorCode.SAME_VENDOR);
        }
        ShopVendorResolver.Vendor vendor = vendorResolver.require(vendorCompanyId, sido, sigungu);
        List<OrderItem> items = orderItemRepository.findAllByOrderId(order.getId());
        List<Long> baseIds = baseProductIds(order, items);
        if (baseIds == null) {
            throw new BusinessException(ShopServiceErrorCode.VENDOR_PRODUCT_MISSING);
        }
        List<OrderItemCommand> commands = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            Long baseId = baseIds.get(i);
            Product target = productRepository.findAllByBaseProductId(baseId).stream()
                .filter(p -> vendorCompanyId.equals(p.getCompanyId()) && p.isEnabled() && !p.isDeleted())
                .min(Comparator.comparing(Product::getId))
                .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.VENDOR_PRODUCT_MISSING));
            commands.add(new OrderItemCommand(target.getId(), null, 0L, items.get(i).getQuantity()));
        }
        long total = total(order, pricer.price(vendorCompanyId, commands).items());
        if (total != expectedTotalAmount) {
            throw new BusinessException(ShopServiceErrorCode.PRICE_CHANGED);
        }
        OrderResult result = updateOrderUseCase.updateOrder(order.getId(), command(order, vendor.adminId(), commands));
        return new ShopOrderResult(result.id(), result.orderNumber(), result.status(), result.totalAmount(), false);
    }

    private Order findOrder(String externalRef, boolean forUpdate) {
        ShopOrderLink link = linkRepository.findByExternalRef(externalRef)
            .filter(l -> allowlist.contains(l.getOrderingCompanyId()))
            .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));
        Optional<Order> found = forUpdate ? orderRepository.findByIdForUpdate(link.getOrderId())
            : orderRepository.findById(link.getOrderId());
        return found.filter(o -> !o.isDeleted())
            .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));
    }

    /** 주문 상품마다 기본 상품 id(같은 순서). 수주사 자체 상품(기본 상품 없음)이 하나라도 있으면 null — 다른 곳에서 같은 상품을 찾을 수 없다. */
    private List<Long> baseProductIds(Order order, List<OrderItem> items) {
        List<Long> ids = new ArrayList<>();
        for (OrderItem item : items) {
            Long baseId = item.getProductId() == null ? null
                : productRepository.findByIdAndCompanyId(item.getProductId(), order.getVendorCompanyId())
                    .map(Product::getBaseProductId).orElse(null);
            if (baseId == null) {
                return null;
            }
            ids.add(baseId);
        }
        return ids.isEmpty() ? null : ids;
    }

    private List<OrderItem> price(Long companyId, List<OrderItem> items, List<Long> baseIds,
                                  Map<Long, Map<Long, Product>> byBaseThenCompany) {
        List<OrderItemCommand> commands = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            commands.add(new OrderItemCommand(byBaseThenCompany.get(baseIds.get(i)).get(companyId).getId(), null, 0L,
                items.get(i).getQuantity()));
        }
        return pricer.price(companyId, commands).items();
    }

    /** 화면 금액 미리보기와 같은 계산: 상품 합계 + 추가 비용 + 조정 */
    private static long total(Order order, List<OrderItem> priced) {
        long amount = priced.stream().mapToLong(OrderItem::getAmount).sum();
        return amount + (order.getExtraCost() != null ? order.getExtraCost() : 0L) + order.getAdjustAmount();
    }

    private static UpdateOrderCommand command(Order o, Long vendorAdminId, List<OrderItemCommand> items) {
        int quantity = items.stream().mapToInt(OrderItemCommand::quantity).sum();
        return new UpdateOrderCommand(vendorAdminId, items.get(0).productId(), null, quantity, 0L, items,
            o.getExtraCost(), o.getDeliveryDate(), o.getDeliveryTimeType(), o.getDeliveryTimeHour(),
            o.getDeliveryTimeMinute(), o.getDeliveryTimeCustom(), o.getAddress(), o.getAddressDetail(), o.getEventType(),
            o.getPlaceName(), o.getRoomName(), o.getEventInfo(), o.getRibbonLeft(), o.getRibbonRight(),
            o.getRibbonExtras(), o.getOrdererName(), o.getOrdererPhone(), o.getRecipientName(), o.getRecipientPhone(),
            o.isSendPhotoToOrderer(), o.isSendPhotoToRecipient(), o.getMessageSchedule(), o.getScheduledMessageHour(),
            o.getScheduledMessageMinute(), o.getAdminMemo(), o.getVendorMemo());
    }
}

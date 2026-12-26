package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.order.dto.OrderItemCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.dto.UpdateOrderCommand;
import com.greenlink.core.application.order.usecase.UpdateOrderUseCase;
import com.greenlink.core.application.orderhistory.OrderActorContext;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.application.shopservice.usecase.UpdateShopOrderDeliveryUseCase;
import com.greenlink.core.domain.admin.model.Admin;
import com.greenlink.core.domain.admin.port.AdminRepository;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderItem;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderItemRepository;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * shop 배송지 수정 반영(#1196). 주문 찾기·허용 발주사 확인은 수주업체 변경(#1072)과 같다.
 * 상품·수주업체를 그대로 넘겨 다시 계산하지 않고(같은 선택이면 기존 줄 유지) 금액·포인트가 바뀌지 않는다.
 */
@Service
public class ShopOrderDeliveryService implements UpdateShopOrderDeliveryUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderDeliveryService.class);
    static final String HISTORY_NOTE = "샵어드민에서 수정";

    private final ShopOrderLinkRepository linkRepository;
    private final ShopOrderingCompanyAllowlist allowlist;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UpdateOrderUseCase updateOrderUseCase;
    private final AdminRepository adminRepository;

    public ShopOrderDeliveryService(ShopOrderLinkRepository linkRepository, ShopOrderingCompanyAllowlist allowlist,
                                    OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                                    UpdateOrderUseCase updateOrderUseCase, AdminRepository adminRepository) {
        this.adminRepository = adminRepository;
        this.linkRepository = linkRepository;
        this.allowlist = allowlist;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.updateOrderUseCase = updateOrderUseCase;
    }

    @Override
    @Transactional
    public ShopOrderResult updateDelivery(String externalRef, String address, String addressDetail, String placeName,
                                          Long actorAdminId) {
        ShopOrderLink link = linkRepository.findByExternalRef(externalRef)
            .filter(l -> allowlist.contains(l.getOrderingCompanyId()))
            .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));
        Order order = orderRepository.findByIdForUpdate(link.getOrderId())
            .filter(o -> !o.isDeleted())
            .orElseThrow(() -> new BusinessException(ShopServiceErrorCode.ORDER_NOT_FOUND));
        if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessException(ShopServiceErrorCode.ORDER_NOT_EDITABLE);
        }
        UpdateOrderCommand cmd = command(order, items(order), address, addressDetail,
            placeName == null ? order.getPlaceName() : placeName);
        // 이력 작업자 = 샵어드민 담당자(같은 온우림 계정), 내용 끝에 "샵어드민에서 수정"(#1198)
        OrderResult result = OrderActorContext.runAs(verifiedActor(actorAdminId, link.getOrderingCompanyId()), HISTORY_NOTE,
            () -> updateOrderUseCase.updateOrder(order.getId(), cmd));
        return new ShopOrderResult(result.id(), result.orderNumber(), result.status(), result.totalAmount(), false);
    }

    /** 그 발주사 소속이거나 슈퍼관리자인 계정만 작업자로. 아니면 null(작업자 없이 기록, 수정은 막지 않는다) */
    private Long verifiedActor(Long adminId, Long orderingCompanyId) {
        if (adminId == null) {
            return null;
        }
        Long verified = adminRepository.findById(adminId)
            .filter(a -> a.isSuperAdmin() || (a.getCompanyId() != null && a.getCompanyId().equals(orderingCompanyId)))
            .map(Admin::getId)
            .orElse(null);
        if (verified == null) {
            log.warn("shop.delivery.actor_not_member adminId={} orderingCompanyId={}", adminId, orderingCompanyId);
        }
        return verified;
    }

    /** 지금 상품 줄 그대로(예전 단일 상품 주문은 주문의 상품). 같은 선택이면 수정 경로가 금액을 다시 계산하지 않는다 */
    private List<OrderItemCommand> items(Order order) {
        List<OrderItem> items = orderItemRepository.findAllByOrderId(order.getId());
        if (items == null || items.isEmpty()) {
            return List.of(new OrderItemCommand(order.getProductId(), order.getProductName(), 0L, order.getQuantity()));
        }
        return items.stream()
            .map(i -> new OrderItemCommand(i.getProductId(), i.getProductName(), i.getUnitPrice(), i.getQuantity()))
            .toList();
    }

    private static UpdateOrderCommand command(Order o, List<OrderItemCommand> items, String address,
                                              String addressDetail, String placeName) {
        int quantity = items.stream().mapToInt(OrderItemCommand::quantity).sum();
        return new UpdateOrderCommand(o.getVendorId(), items.get(0).productId(), items.get(0).productName(), quantity,
            0L, items, o.getExtraCost(), o.getDeliveryDate(), o.getDeliveryTimeType(), o.getDeliveryTimeHour(),
            o.getDeliveryTimeMinute(), o.getDeliveryTimeCustom(), address, addressDetail, o.getEventType(),
            placeName, o.getRoomName(), o.getEventInfo(), o.getRibbonLeft(), o.getRibbonRight(),
            o.getRibbonExtras(), o.getOrdererName(), o.getOrdererPhone(), o.getRecipientName(), o.getRecipientPhone(),
            o.isSendPhotoToOrderer(), o.isSendPhotoToRecipient(), o.getMessageSchedule(), o.getScheduledMessageHour(),
            o.getScheduledMessageMinute(), o.getAdminMemo(), o.getVendorMemo());
    }
}

package com.greenlink.core.application.shopservice.service;

import com.greenlink.core.application.order.dto.CreateOrderCommand;
import com.greenlink.core.application.order.dto.OrderItemCommand;
import com.greenlink.core.application.order.dto.OrderResult;
import com.greenlink.core.application.order.service.OrderItemPricer;
import com.greenlink.core.application.order.usecase.CreateOrderUseCase;
import com.greenlink.core.application.shopservice.dto.PlaceShopOrderCommand;
import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.domain.order.model.OrderItem;
import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.shopservice.ShopServiceErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 검증 → 발주 생성 → 연결 기록을 한 트랜잭션으로 묶는다. 어느 단계든 실패하면 전부 롤백된다. */
@Service
public class ShopOrderWriter {

    private final ShopOrderingCompanyAllowlist allowlist;
    private final ShopVendorResolver vendorResolver;
    private final OrderItemPricer orderItemPricer;
    private final CreateOrderUseCase createOrderUseCase;
    private final ShopOrderLinkRepository linkRepository;

    public ShopOrderWriter(ShopOrderingCompanyAllowlist allowlist,
                           ShopVendorResolver vendorResolver,
                           OrderItemPricer orderItemPricer,
                           CreateOrderUseCase createOrderUseCase,
                           ShopOrderLinkRepository linkRepository) {
        this.allowlist = allowlist;
        this.vendorResolver = vendorResolver;
        this.orderItemPricer = orderItemPricer;
        this.createOrderUseCase = createOrderUseCase;
        this.linkRepository = linkRepository;
    }

    @Transactional
    public ShopOrderResult create(PlaceShopOrderCommand cmd) {
        allowlist.require(cmd.orderingCompanyId());
        ShopVendorResolver.Vendor vendor = vendorResolver.require(cmd.vendorCompanyId(), cmd.sido(), cmd.sigungu());

        List<OrderItemCommand> items = cmd.items().stream()
                .map(i -> new OrderItemCommand(i.productId(), null, 0L, i.quantity()))
                .toList();

        if (cmd.expectedTotalAmount() != null) {
            long total = orderItemPricer.price(vendor.company().getId(), items).items().stream()
                    .mapToLong(OrderItem::getAmount).sum();
            if (total != cmd.expectedTotalAmount()) {
                throw new BusinessException(ShopServiceErrorCode.PRICE_CHANGED);
            }
        }

        OrderResult order = createOrderUseCase.createOrder(toCreateOrderCommand(cmd, vendor.adminId(), items));
        linkRepository.saveAndFlush(ShopOrderLink.create(cmd.externalRef(), order.id(), cmd.orderingCompanyId()));
        return new ShopOrderResult(order.id(), order.orderNumber(), order.status(), order.totalAmount(), false);
    }

    private static CreateOrderCommand toCreateOrderCommand(PlaceShopOrderCommand c, Long vendorAdminId,
                                                           List<OrderItemCommand> items) {
        int totalQuantity = items.stream().mapToInt(OrderItemCommand::quantity).sum();
        return new CreateOrderCommand(
                vendorAdminId,
                c.orderingCompanyId(),
                items.get(0).productId(),
                null,
                totalQuantity,
                0L,
                items,
                null,
                c.deliveryDate(),
                c.deliveryTimeType(),
                c.deliveryTimeHour(),
                c.deliveryTimeMinute(),
                c.deliveryTimeCustom(),
                c.address(),
                c.addressDetail(),
                c.eventType(),
                c.placeName(),
                c.roomName(),
                c.eventInfo(),
                c.ribbonLeft(),
                c.ribbonRight(),
                c.ribbonExtras(),
                c.ordererName(),
                c.ordererPhone(),
                c.recipientName(),
                c.recipientPhone(),
                c.sendPhotoToOrderer(),
                c.sendPhotoToRecipient(),
                c.messageSchedule(),
                c.scheduledMessageHour(),
                c.scheduledMessageMinute(),
                null,
                c.vendorMemo());
    }
}

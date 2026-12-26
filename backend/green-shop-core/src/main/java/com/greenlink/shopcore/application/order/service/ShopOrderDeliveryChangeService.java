package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.usecase.ShopOrderDeliveryChangeUseCase;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 발주된 주문 배송지 수정(#1196). 온우림 호출이 있어 트랜잭션을 두지 않는다 — 온우림(주문 수정·이력·팩스 재발송)에 먼저 반영하고,
 * 성공하면 shop 주문 저장·감사 로그를 writer 트랜잭션으로 남긴다. 온우림이 거절하면 shop 주문은 그대로.
 */
@Service
public class ShopOrderDeliveryChangeService implements ShopOrderDeliveryChangeUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderDeliveryChangeService.class);

    private final ShopOrderRepository orderRepository;
    private final OnurimOrderGateway gateway;
    private final BrandAccessUseCase brandAccess;
    private final ShopOrderDeliveryWriter writer;

    public ShopOrderDeliveryChangeService(ShopOrderRepository orderRepository, OnurimOrderGateway gateway,
                                          BrandAccessUseCase brandAccess, ShopOrderDeliveryWriter writer) {
        this.orderRepository = orderRepository;
        this.gateway = gateway;
        this.brandAccess = brandAccess;
        this.writer = writer;
    }

    @Override
    public DeliveryChanged changeDelivery(ManagementActor actor, Long brandId, Long orderId, String deliveryPlace,
                                          String addressDetail, Long expectedVersion) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (expectedVersion == null || !expectedVersion.equals(order.getVersion())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_CONFLICT);
        }
        // 읽어 온 주문에 먼저 적용해 검증·변경 항목을 본다(저장은 온우림 성공 뒤 writer 가 다시 읽어서)
        List<String> changes = order.changeDelivery(deliveryPlace, addressDetail);
        if (changes.isEmpty()) {
            return new DeliveryChanged(order, changes, order.isAcceptedByVendor());
        }
        ShopOrderDetails d = order.getDetails();
        try {
            // 장소명은 비운다 — 배송지는 한 칸(#1192), 온우림 주문서도 주소 칸에 그대로.
            // 샵어드민 계정 = 온우림 계정이라 담당자 번호를 넘기면 온우림 이력 작업자로 남는다(#1198)
            gateway.updateDelivery(order.getOnurimRef(), d.deliveryAddress(), d.deliveryAddressDetail(), "",
                actor.adminId());
        } catch (OnurimOrderException e) {
            throw translate(order, e);
        }
        boolean accepted = vendorAccepted(order);
        try {
            return new DeliveryChanged(writer.apply(brandId, orderId, d.deliveryAddress(), d.deliveryAddressDetail(),
                changes, accepted), changes, accepted);
        } catch (RuntimeException e) {
            // 온우림은 바뀌었는데 shop 저장이 실패 — 다시 저장하면 같은 값이라 온우림은 그대로(수정 이력만 하나 더)
            log.error("shop.order.delivery.save_failed_after_onurim orderNo={} reason={}", order.getOrderNo(), e.toString());
            throw e;
        }
    }

    /** 방금 온우림 상태로 수락 여부를 본다(못 읽으면 최근에 읽은 진행 상태). 안내 문구용이라 저장하지 않는다. */
    private boolean vendorAccepted(ShopOrder order) {
        try {
            return gateway.status(order.getOnurimRef())
                .map(s -> OnurimProgress.ACCEPTED.equals(s.status()))
                .orElse(order.isAcceptedByVendor());
        } catch (RuntimeException e) {
            log.warn("shop.order.delivery.status_failed orderNo={} reason={}", order.getOrderNo(), e.toString());
            return order.isAcceptedByVendor();
        }
    }

    private static ShopBusinessException translate(ShopOrder order, OnurimOrderException e) {
        if ("SHOPSVC_009".equals(e.getCode())) {
            return new ShopBusinessException(ShopErrorCode.ORDER_DELIVERY_NOT_EDITABLE);
        }
        log.warn("shop.order.delivery.failed orderNo={} code={} reason={}", order.getOrderNo(), e.getCode(),
            e.getMessage());
        return new ShopBusinessException(ShopErrorCode.ORDER_DELIVERY_FAILED);
    }
}

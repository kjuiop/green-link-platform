package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.VendorCandidate;
import com.greenlink.shopcore.application.order.usecase.ShopOrderReassignUseCase;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.vendorregion.model.RegionNames;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 거절 주문 재발주(#1072). 온우림 호출이 있어 트랜잭션을 두지 않는다 — 수주사 변경·포인트는 온우림이 한 트랜잭션으로 처리하고,
 * shop 은 성공한 뒤 진행 상태(applier 트랜잭션)와 감사 로그만 남긴다.
 */
@Service
public class ShopOrderReassignService implements ShopOrderReassignUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderReassignService.class);

    /** 온우림 오류 코드 → shop 안내 */
    private static final Map<String, ShopErrorCode> ERRORS = Map.of(
        "POINT_001", ShopErrorCode.ORDER_REASSIGN_POINT,
        "SHOPSVC_003", ShopErrorCode.ORDER_REASSIGN_PRICE_CHANGED,
        "SHOPSVC_002", ShopErrorCode.ORDER_REASSIGN_VENDOR,
        "SHOPSVC_007", ShopErrorCode.ORDER_REASSIGN_VENDOR,
        "SHOPSVC_008", ShopErrorCode.ORDER_REASSIGN_VENDOR,
        "SHOPSVC_006", ShopErrorCode.ORDER_REASSIGN_NOT_REJECTED);

    private final ShopOrderRepository orderRepository;
    private final OnurimOrderGateway gateway;
    private final BrandAccessUseCase brandAccess;
    private final ShopOrderProgressApplier applier;
    private final AuditRecorder audit;
    private final Clock clock;

    public ShopOrderReassignService(ShopOrderRepository orderRepository, OnurimOrderGateway gateway,
                                    BrandAccessUseCase brandAccess, ShopOrderProgressApplier applier,
                                    AuditRecorder audit, Clock clock) {
        this.orderRepository = orderRepository;
        this.gateway = gateway;
        this.brandAccess = brandAccess;
        this.applier = applier;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public List<VendorCandidate> candidates(ManagementActor actor, Long brandId, Long orderId) {
        ShopOrder order = loadRejected(actor, brandId, orderId);
        try {
            ShopOrderDetails d = order.getDetails();
            return gateway.vendorCandidates(order.getOnurimRef(), RegionNames.fullSido(d.sido()),
                RegionNames.onurimSigungu(d.sido(), d.sigungu()));
        } catch (OnurimOrderException e) {
            throw translate(order, e);
        }
    }

    @Override
    public ShopOrder reassign(ManagementActor actor, Long brandId, Long orderId, Long vendorCompanyId,
                              long expectedTotalAmount) {
        ShopOrder order = loadRejected(actor, brandId, orderId);
        String before = currentVendor(order);
        try {
            // 온우림은 정식 지역명(서울특별시)으로 맞춘다 — 처음 발주(ShopOrderHandOffService)와 같은 변환
            ShopOrderDetails d = order.getDetails();
            gateway.reassign(order.getOnurimRef(), vendorCompanyId, expectedTotalAmount, RegionNames.fullSido(d.sido()),
                RegionNames.onurimSigungu(d.sido(), d.sigungu()));
        } catch (OnurimOrderException e) {
            throw translate(order, e);
        }
        String after = refreshProgress(order, expectedTotalAmount);
        audit.recordAfterCommit(AuditEntry.of(AuditAction.ORDER_REASSIGN_ONURIM, null, brandId, "ORDER", orderId,
            order.getOrderNo() + " · " + (before == null ? "-" : before) + " → " + (after == null ? "수주사 #" + vendorCompanyId : after)
                + " · 온우림 결제 " + String.format("%,d원", expectedTotalAmount)));
        return orderRepository.findByIdAndBrandId(orderId, brandId).orElse(order);
    }

    private ShopOrder loadRejected(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.getStatus() != ShopOrderStatus.ORDERED
                || !OnurimProgress.REJECTED.equals(order.getProgress().status())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REASSIGN_NOT_REJECTED);
        }
        return order;
    }

    /** 바로 온우림 상태를 다시 읽어 반영(실패해도 재발주는 끝났으므로 발주대기로 둔다 — 다음 조회가 바로잡는다). */
    private String refreshProgress(ShopOrder order, long onurimAmount) {
        LocalDateTime now = LocalDateTime.now(clock);
        OnurimProgress latest;
        try {
            latest = gateway.status(order.getOnurimRef())
                .map(s -> new OnurimProgress(s.status(), s.acceptedAt(), s.completedAt(), now, s.vendorName()))
                .orElse(new OnurimProgress(OnurimProgress.PENDING, null, null, now, null));
        } catch (RuntimeException e) {
            log.warn("shop.order.reassign.status_failed orderNo={} reason={}", order.getOrderNo(), e.toString());
            latest = new OnurimProgress(OnurimProgress.PENDING, null, null, now, null);
        }
        applier.applyReassigned(order.getId(), latest, onurimAmount);
        return latest.vendorName();
    }

    private static String currentVendor(ShopOrder order) {
        String name = order.getProgress().vendorName();
        return name != null ? name : order.getItems().get(0).getVendorName();
    }

    private static ShopBusinessException translate(ShopOrder order, OnurimOrderException e) {
        ShopErrorCode code = e.getCode() == null ? null : ERRORS.get(e.getCode());
        if (code == null) {
            log.warn("shop.order.reassign.failed orderNo={} code={} reason={}", order.getOrderNo(), e.getCode(),
                e.getMessage());
            code = ShopErrorCode.ORDER_REASSIGN_FAILED;
        }
        return new ShopBusinessException(code);
    }
}

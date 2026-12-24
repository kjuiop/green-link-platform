package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.usecase.ShopOrderHandOffUseCase;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * 결제 완료 → 온우림 발주. 온우림 호출은 트랜잭션 밖에서 하고, 결과는 주문을 다시 읽어 상태를 바꾼 뒤 저장한다
 * (그사이 다른 경로가 먼저 발주 완료로 바꿨으면 결과를 버린다). 같은 주문번호(externalRef)는 온우림이 한 번만 만든다.
 */
@Service
public class ShopOrderHandOffService implements ShopOrderHandOffUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderHandOffService.class);

    static final int MAX_ATTEMPTS = 12;
    static final Duration RETRY_DELAY = Duration.ofMinutes(5);
    static final int DUE_BATCH = 50;
    private static final Map<String, String> FAIL_REASON = Map.of(
        "SHOPSVC_001", "온우림에서 이 브랜드 회사의 SHOP_ORDER 기능이 꺼져 있어요",
        "SHOPSVC_002", "꽃집이 주문을 받을 수 없어요 (영업 중지·노출 꺼짐·배송 지역 밖)",
        "SHOPSVC_003", "온우림 상품 금액이 주문 때와 달라요",
        "SHOPSVC_005", "같은 주문번호가 다른 발주사로 이미 등록돼 있어요");

    private final ShopOrderRepository orderRepository;
    private final OnurimOrderGateway gateway;
    private final BrandAccessUseCase brandAccess;
    private final Clock clock;
    private final boolean testPaymentEnabled;
    private final AuditRecorder audit;
    private final ShopOrderHandOffWriter writer;

    public ShopOrderHandOffService(ShopOrderRepository orderRepository, OnurimOrderGateway gateway,
                                   BrandAccessUseCase brandAccess, Clock clock,
                                   @Value("${shop.order.test-payment-enabled:false}") boolean testPaymentEnabled,
                                   AuditRecorder audit, ShopOrderHandOffWriter writer) {
        this.writer = writer;
        this.audit = audit;
        this.orderRepository = orderRepository;
        this.gateway = gateway;
        this.brandAccess = brandAccess;
        this.clock = clock;
        this.testPaymentEnabled = testPaymentEnabled;
    }

    @Override
    public boolean testPaymentEnabled() {
        return testPaymentEnabled;
    }

    @Override
    public ShopOrder markPaidForTest(ManagementActor actor, Long brandId, Long orderId) {
        if (!testPaymentEnabled || actor.role() != ShopRole.SUPER_ADMIN) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_TEST_PAYMENT_DISABLED);
        }
        ShopOrder order = load(actor, brandId, orderId);
        if (!order.markPaid(LocalDateTime.now(clock))) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_STATE_INVALID);
        }
        writer.save(order);
        audit.recordAfterCommit(AuditEntry.of(AuditAction.ORDER_TEST_PAYMENT, null, brandId, "ORDER", orderId, order.getOrderNo()));
        handOff(orderId);
        return reload(orderId);
    }

    @Override
    public ShopOrder retryFailed(ManagementActor actor, Long brandId, Long orderId) {
        if (actor.role() != ShopRole.SUPER_ADMIN) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_FORBIDDEN);
        }
        ShopOrder order = load(actor, brandId, orderId);
        if (!order.retryOrder(LocalDateTime.now(clock))) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_STATE_INVALID);
        }
        writer.save(order);
        audit.recordAfterCommit(AuditEntry.of(AuditAction.ORDER_RETRY_ONURIM, null, brandId, "ORDER", orderId, order.getOrderNo()));
        handOff(orderId);
        return reload(orderId);
    }

    @Override
    public int handOffDue() {
        List<ShopOrder> due = orderRepository.findDueForOnurim(LocalDateTime.now(clock), DUE_BATCH);
        for (ShopOrder o : due) {
            // 한 주문의 예상 못 한 오류가 같은 배치의 나머지 발주를 막지 않게 한다(다음 주기에 다시 시도)
            try {
                handOff(o.getId());
            } catch (RuntimeException e) {
                log.error("shop.order.handoff.unexpected orderId={}", o.getId(), e);
            }
        }
        return due.size();
    }

    @Override
    public void handOff(Long orderId) {
        ShopOrder order = orderRepository.findById(orderId).orElse(null);
        if (order == null || !order.isAwaitingOnurim()) {
            return;
        }
        OnurimOrderRequest request;
        try {
            request = toRequest(order);
        } catch (IllegalStateException e) {
            record(orderId, o -> o.markAttemptFailed(e.getMessage(), false, now(), MAX_ATTEMPTS, RETRY_DELAY));
            return;
        }
        try {
            OnurimOrderGateway.Placed placed = gateway.place(request);
            record(orderId, o -> o.markOrdered(placed.orderId(), placed.orderNumber()));
            log.info("shop.order.handoff.ok orderNo={} onurimOrderNumber={}", order.getOrderNo(), placed.orderNumber());
        } catch (OnurimOrderException e) {
            String reason = e.isRetryable()
                ? "온우림 연결 실패: " + e.getMessage()
                : FAIL_REASON.getOrDefault(e.getCode(), e.getMessage());
            record(orderId, o -> o.markAttemptFailed(reason, e.isRetryable(), now(), MAX_ATTEMPTS, RETRY_DELAY));
            log.warn("shop.order.handoff.failed orderNo={} retryable={} code={} reason={}",
                order.getOrderNo(), e.isRetryable(), e.getCode(), e.getMessage());
        }
    }

    /** 최신 상태를 다시 읽어 바꾼다. 이미 다른 경로가 처리했으면(결제 완료가 아니면) 버린다. */
    private void record(Long orderId, Predicate<ShopOrder> transition) {
        try {
            writer.record(orderId, transition);
        } catch (RuntimeException e) {
            log.error("shop.order.handoff.record_failed orderId={}", orderId, e);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private ShopOrder load(ManagementActor actor, Long brandId, Long orderId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        return orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
    }

    private ShopOrder reload(Long orderId) {
        return orderRepository.findById(orderId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
    }

    /** shop 주문 → 온우림 표기. 넘길 수 없는 주문은 IllegalStateException(이유). */
    static OnurimOrderRequest toRequest(ShopOrder order) {
        return OnurimOrderRequests.forAiFlower(order);
    }
}

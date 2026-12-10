package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.usecase.ShopOrderProgressUseCase;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 온우림 진행 상태 가져오기. 온우림 호출은 트랜잭션 밖에서 하고, 결과는 주문을 다시 읽어 반영한다.
 * 호출 실패·연결 없음은 마지막 상태를 그대로 두고 로그만 남긴다(화면은 마지막 상태로 보인다).
 */
@Service
public class ShopOrderProgressService implements ShopOrderProgressUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderProgressService.class);

    static final Duration ON_OPEN_INTERVAL = Duration.ofMinutes(1);
    static final Duration SCHEDULED_INTERVAL = Duration.ofMinutes(10);
    static final Duration WINDOW_PAST = Duration.ofDays(2);
    static final Duration WINDOW_FUTURE = Duration.ofDays(7);
    static final int DUE_BATCH = 100;

    private final ShopOrderRepository orderRepository;
    private final OnurimOrderGateway gateway;
    private final ShopOrderProgressApplier applier;
    private final Clock clock;

    public ShopOrderProgressService(ShopOrderRepository orderRepository, OnurimOrderGateway gateway,
                                    ShopOrderProgressApplier applier, Clock clock) {
        this.orderRepository = orderRepository;
        this.gateway = gateway;
        this.applier = applier;
        this.clock = clock;
    }

    @Override
    public void refresh(Long orderId) {
        try {
            orderRepository.findById(orderId)
                .filter(o -> o.needsProgressRefresh(now(), ON_OPEN_INTERVAL))
                .ifPresent(this::fetchAndApply);
        } catch (RuntimeException e) {
            log.warn("shop.order.progress.failed orderId={} reason={}", orderId, e.toString());
        }
    }

    @Override
    public int refreshDue() {
        LocalDateTime now = now();
        List<ShopOrder> due = orderRepository.findProgressDue(now.minus(WINDOW_PAST), now.plus(WINDOW_FUTURE),
            now.minus(SCHEDULED_INTERVAL), DUE_BATCH);
        for (ShopOrder o : due) {
            try {
                fetchAndApply(o);
            } catch (RuntimeException e) {
                log.warn("shop.order.progress.failed orderId={} reason={}", o.getId(), e.toString());
            }
        }
        return due.size();
    }

    private void fetchAndApply(ShopOrder order) {
        Optional<OnurimOrderGateway.Status> found;
        try {
            found = gateway.status(order.getOnurimRef());
        } catch (OnurimOrderException e) {
            log.warn("shop.order.progress.unavailable orderNo={} code={} reason={}", order.getOrderNo(), e.getCode(),
                e.getMessage());
            return;
        }
        if (found.isEmpty()) {
            log.warn("shop.order.progress.not_linked orderNo={}", order.getOrderNo());
            return;
        }
        OnurimOrderGateway.Status s = found.get();
        OnurimProgress latest = new OnurimProgress(s.status(), s.acceptedAt(), s.completedAt(), now(), s.vendorName());
        applier.apply(order.getId(), latest);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

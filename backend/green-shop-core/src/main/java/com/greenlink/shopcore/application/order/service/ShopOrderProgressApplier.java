package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 받아 온 온우림 진행 상태를 주문에 반영한다. 이번에 배송 완료가 되면 같은 트랜잭션에서 포인트를 적립한다
 * (진행 저장과 적립 중 하나만 남지 않게). 온우림 호출은 호출자가 트랜잭션 밖에서 한다.
 */
@Component
public class ShopOrderProgressApplier {

    private final ShopOrderRepository orderRepository;
    private final ShopPointLedger pointLedger;
    private final Clock clock;

    private final ShopLedgerRecorder ledger;

    public ShopOrderProgressApplier(ShopOrderRepository orderRepository, ShopPointLedger pointLedger, Clock clock,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.orderRepository = orderRepository;
        this.pointLedger = pointLedger;
        this.clock = clock;
    }

    /** @return 반영했으면 true */
    @Transactional
    public boolean apply(Long orderId, OnurimProgress latest) {
        ShopOrder order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return false;
        }
        boolean wasDelivered = isDelivered(order.getProgress());
        if (!order.applyProgress(latest)) {
            return false;
        }
        ledger.sync(orderRepository.save(order));
        if (!wasDelivered && isDelivered(latest)) {
            pointLedger.earnForDelivery(order, LocalDateTime.now(clock));
        }
        return true;
    }

    /**
     * 다른 수주사 재발주 뒤(#1111): 온우림에 낸 금액을 원가로 바꾸고 진행 상태를 반영한다.
     * 진행 상태가 같아도 금액은 저장한다.
     */
    @Transactional
    public void applyReassigned(Long orderId, OnurimProgress latest, long onurimAmount) {
        ShopOrder order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return;
        }
        boolean amountChanged = order.markReassigned(onurimAmount);
        boolean progressChanged = order.applyProgress(latest);
        if (amountChanged || progressChanged) {
            ledger.sync(orderRepository.save(order));
        }
    }

    private static boolean isDelivered(OnurimProgress p) {
        return p != null && OnurimProgress.DELIVERED.equals(p.status());
    }
}

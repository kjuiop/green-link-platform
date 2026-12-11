package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.order.usecase.ShopOrderExpiryUseCase;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class ShopOrderExpiryService implements ShopOrderExpiryUseCase {

    private final ShopOrderRepository orderRepository;
    private final Clock clock;

    private final ShopLedgerRecorder ledger;

    public ShopOrderExpiryService(ShopOrderRepository orderRepository, Clock clock,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int expireOverdue() {
        LocalDateTime now = LocalDateTime.now(clock);
        int count = 0;
        for (ShopOrder order : orderRepository.findPendingExpired(now)) {
            if (order.expire(now)) {
                ledger.sync(orderRepository.save(order));
                count++;
            }
        }
        return count;
    }
}

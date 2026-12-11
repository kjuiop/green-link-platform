package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * AI flower 결제·발주 경로의 주문 저장(#1111). 주문 저장과 장부 기록을 한 트랜잭션으로 묶는다.
 * 온우림 호출은 {@link ShopOrderHandOffService} 가 이 밖(트랜잭션 없음)에서 한다.
 */
@Component
public class ShopOrderHandOffWriter {

    private final ShopOrderRepository orderRepository;
    private final ShopLedgerRecorder ledger;

    public ShopOrderHandOffWriter(ShopOrderRepository orderRepository, ShopLedgerRecorder ledger) {
        this.orderRepository = orderRepository;
        this.ledger = ledger;
    }

    @Transactional
    public ShopOrder save(ShopOrder order) {
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        return saved;
    }

    /** 최신 상태를 다시 읽어 transition 이 true 면 저장. 이미 다른 경로가 처리했으면(false) 버린다. */
    @Transactional
    public Optional<ShopOrder> record(Long orderId, Predicate<ShopOrder> transition) {
        return orderRepository.findById(orderId).filter(transition).map(this::saveInTx);
    }

    private ShopOrder saveInTx(ShopOrder order) {
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        return saved;
    }
}

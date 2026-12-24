package com.greenlink.shopcore.application.payment.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPayment;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 결제 승인 결과를 주문에 기록한다. 주문 행을 잠그고 읽어, 같은 주문에 승인 요청이 동시에 와도 한 번만 결제 완료가 된다.
 * 토스 호출은 이 트랜잭션 밖(ShopPaymentService)에서 끝난 뒤에 부른다.
 */
@Component
public class ShopPaymentRecorder {

    private final ShopOrderRepository orderRepository;

    private final ShopLedgerRecorder ledger;

    public ShopPaymentRecorder(ShopOrderRepository orderRepository,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.orderRepository = orderRepository;
    }

    /** paid=true 면 결제 완료(이번에 기록했거나 같은 결제 키로 이미 기록됨), false 면 그사이 만료·다른 상태라 기록하지 않음 */
    public record Outcome(ShopOrder order, boolean paid) {}

    @Transactional
    public Outcome record(Long orderId, ShopOrderPayment payment, LocalDateTime now) {
        ShopOrder order = orderRepository.findByIdForUpdate(orderId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.isPaidWith(payment.paymentKey())) {
            return new Outcome(order, true);
        }
        if (!order.markPaid(now, payment)) {
            return new Outcome(order, false);
        }
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        return new Outcome(saved, true);
    }
}

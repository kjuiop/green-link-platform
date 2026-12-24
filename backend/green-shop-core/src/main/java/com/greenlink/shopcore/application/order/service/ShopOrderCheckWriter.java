package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 주문 확인 저장 + 감사 로그 한 트랜잭션(#1085). 이미 확인된 주문이면 저장·로그 없이 그대로 돌려준다 */
@Component
public class ShopOrderCheckWriter {

    private final ShopOrderRepository orderRepository;
    private final AuditRecorder audit;

    private final ShopLedgerRecorder ledger;

    public ShopOrderCheckWriter(ShopOrderRepository orderRepository, AuditRecorder audit,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.orderRepository = orderRepository;
        this.audit = audit;
    }

    @Transactional
    public ShopOrder check(Long brandId, Long orderId, String byName, LocalDateTime now) {
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (!order.check(byName, now)) {
            return order;
        }
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        audit.record(AuditEntry.of(AuditAction.ORDER_CHECK, null, brandId, "ORDER", saved.getId(),
            saved.getOrderNo() + (saved.getCheckedByName() == null ? "" : " · " + saved.getCheckedByName())));
        return saved;
    }
}

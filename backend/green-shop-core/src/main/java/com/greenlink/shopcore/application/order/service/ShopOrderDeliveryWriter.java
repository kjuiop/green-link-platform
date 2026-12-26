package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 온우림에 반영한 배송지를 주문에 저장 + 감사 로그(주문 이력)를 한 트랜잭션으로(#1196). 서비스와 다른 빈 — 자기 호출 금지(#1053). */
@Component
public class ShopOrderDeliveryWriter {

    private final ShopOrderRepository orderRepository;
    private final AuditRecorder audit;
    private final ShopLedgerRecorder ledger;

    public ShopOrderDeliveryWriter(ShopOrderRepository orderRepository, AuditRecorder audit, ShopLedgerRecorder ledger) {
        this.orderRepository = orderRepository;
        this.audit = audit;
        this.ledger = ledger;
    }

    @Transactional
    public ShopOrder apply(Long brandId, Long orderId, String address, String addressDetail, List<String> changes,
                           boolean vendorAccepted) {
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.changeDelivery(address, addressDetail).isEmpty()) {
            return order;
        }
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved); // 금액은 그대로지만 주문 저장마다 장부를 맞춘다(LedgerSyncCoverageTest)
        audit.record(AuditEntry.of(AuditAction.ORDER_UPDATE, null, brandId, "ORDER", saved.getId(),
            saved.getOrderNo() + " 배송지 수정(온우림 반영): " + String.join(", ", changes)
                + (vendorAccepted ? " · 꽃집 수락 후라 온우림이 팩스 재발송" : "")));
        return saved;
    }
}

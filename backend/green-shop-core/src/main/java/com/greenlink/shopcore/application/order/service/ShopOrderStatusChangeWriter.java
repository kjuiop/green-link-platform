package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** 상태 변경 저장 + 감사 로그 한 트랜잭션(#1091) */
@Component
public class ShopOrderStatusChangeWriter {

    static final Map<ShopCustomerOrderStatus, String> LABEL = Map.of(
        ShopCustomerOrderStatus.RECEIVED, "접수",
        ShopCustomerOrderStatus.ON_HOLD, "보류",
        ShopCustomerOrderStatus.COMPLETED, "완료",
        ShopCustomerOrderStatus.CANCELLED, "취소");

    private final ShopOrderRepository orderRepository;
    private final AuditRecorder audit;

    private final ShopLedgerRecorder ledger;

    public ShopOrderStatusChangeWriter(ShopOrderRepository orderRepository, AuditRecorder audit,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.orderRepository = orderRepository;
        this.audit = audit;
    }

    @Transactional
    public ShopOrder change(Long brandId, Long orderId, ShopOrderStatusChange change, String reason) {
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        ShopCustomerOrderStatus before = order.getOrderStatus();
        order.changeStatus(change);
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        audit.record(AuditEntry.of(AuditAction.ORDER_STATUS_CHANGE, null, brandId, "ORDER", saved.getId(),
            saved.getOrderNo() + " " + LABEL.get(before) + " → " + LABEL.get(saved.getOrderStatus())
                + (reason == null ? "" : " · " + reason)));
        return saved;
    }
}

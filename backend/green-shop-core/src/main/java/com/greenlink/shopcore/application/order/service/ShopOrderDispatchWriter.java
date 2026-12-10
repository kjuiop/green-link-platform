package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 직원 발주 확정 결과 기록(#1107): 주문 다시 읽기 → 발주완료·상품 줄 매핑 → 저장 → 감사 로그를 한 트랜잭션으로. */
@Component
public class ShopOrderDispatchWriter {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderDispatchWriter.class);

    private final ShopOrderRepository orderRepository;
    private final AuditRecorder audit;

    public ShopOrderDispatchWriter(ShopOrderRepository orderRepository, AuditRecorder audit) {
        this.orderRepository = orderRepository;
        this.audit = audit;
    }

    /** 이미 다른 요청이 기록했으면(미발주가 아님) 바꾸지 않고 empty. */
    @Transactional
    public Optional<ShopOrder> recordDispatched(Long brandId, Long orderId, List<ShopOrderItem> mapped,
                                                Long onurimOrderId, String onurimOrderNumber, String vendorName,
                                                LocalDateTime now) {
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId).orElse(null);
        if (order == null || !order.markDispatched(mapped, onurimOrderId, onurimOrderNumber, vendorName, now)) {
            log.warn("shop.order.dispatch.already_recorded orderId={} onurimOrderNumber={}", orderId, onurimOrderNumber);
            return Optional.empty();
        }
        ShopOrder saved = orderRepository.save(order);
        long onurimTotal = mapped.stream().mapToLong(i -> i.getOnurimPrice() * i.getQuantity()).sum();
        audit.record(AuditEntry.of(AuditAction.ORDER_DISPATCH, null, brandId, "ORDER", saved.getId(),
            saved.getOrderNo() + " · " + vendorName + " · 발주가 " + String.format("%,d원", onurimTotal)
                + " · 온우림 " + onurimOrderNumber));
        return Optional.of(saved);
    }
}

package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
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
import java.util.Objects;
import java.util.Optional;

/** 직원 발주 확정 결과 기록(#1107): 주문 다시 읽기 → 발주완료·상품 줄 매핑 → 저장 → 감사 로그를 한 트랜잭션으로. */
@Component
public class ShopOrderDispatchWriter {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderDispatchWriter.class);

    private final ShopOrderRepository orderRepository;
    private final AuditRecorder audit;

    private final ShopLedgerRecorder ledger;

    public ShopOrderDispatchWriter(ShopOrderRepository orderRepository, AuditRecorder audit,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.orderRepository = orderRepository;
        this.audit = audit;
    }

    /**
     * 이미 다른 요청이 기록했으면(미발주가 아님) 바꾸지 않고 empty.
     * expectedVersion: 발주 전에 확인한 주문 버전. 그사이 다른 관리자가 수정했어도 온우림 주문은 이미 생겼으니 기록하되,
     * 상품 줄은 온우림에 보낸 매핑으로 바뀌므로 경고·감사 로그에 남겨 확인하게 한다.
     * ref: 이번에 보낸 온우림 참조번호(#1109). note: 감사 로그에 덧붙일 말(다시 발주·비슷한 주문 확인).
     */
    @Transactional
    public Optional<ShopOrder> recordDispatched(Long brandId, Long orderId, Long expectedVersion, String ref,
                                                List<ShopOrderItem> mapped, Long onurimOrderId,
                                                String onurimOrderNumber, String vendorName, String note,
                                                LocalDateTime now) {
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId).orElse(null);
        boolean revisedMeanwhile = order != null && !Objects.equals(expectedVersion, order.getVersion());
        if (order == null || !order.markDispatched(mapped, ref, onurimOrderId, onurimOrderNumber, vendorName, now)) {
            log.warn("shop.order.dispatch.already_recorded orderId={} onurimOrderNumber={}", orderId, onurimOrderNumber);
            return Optional.empty();
        }
        if (revisedMeanwhile) {
            log.warn("shop.order.dispatch.revised_meanwhile orderId={} expectedVersion={} version={}", orderId,
                expectedVersion, order.getVersion());
        }
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        long onurimTotal = mapped.stream().mapToLong(i -> i.getOnurimPrice() * i.getQuantity()).sum();
        audit.record(AuditEntry.of(AuditAction.ORDER_DISPATCH, null, brandId, "ORDER", saved.getId(),
            saved.getOrderNo() + " · " + vendorName + " · 발주가 " + String.format("%,d원", onurimTotal)
                + " · 온우림 " + onurimOrderNumber + (note == null ? "" : note)
                + (revisedMeanwhile ? " · 발주 중 수정됨(상품 줄은 온우림에 보낸 내용으로)" : "")));
        return Optional.of(saved);
    }
}

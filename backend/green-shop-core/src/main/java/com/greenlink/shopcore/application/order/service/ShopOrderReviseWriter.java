package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder;
import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 주문 수정: 주문·상품 줄 교체·고객 다시 연결·감사 로그를 한 트랜잭션으로(#1093) */
@Component
public class ShopOrderReviseWriter {

    private final ShopOrderRepository orderRepository;
    private final ShopCustomerRepository customerRepository;
    private final AuditRecorder audit;
    private final OrderWriteSupport support;

    private final ShopLedgerRecorder ledger;

    public ShopOrderReviseWriter(ShopOrderRepository orderRepository, BrandSaleSettingRepository saleSettingRepository,
                                 ShopCustomerRepository customerRepository, AuditRecorder audit, OwnProductRepository ownProductRepository,
            ShopLedgerRecorder ledger) {
        this.ledger = ledger;
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.audit = audit;
        this.support = new OrderWriteSupport(saleSettingRepository, customerRepository, ownProductRepository);
    }

    @Transactional
    public ShopOrder revise(Long brandId, Long orderId, ReceiveOrderCommand command, Long expectedVersion,
                            LocalDateTime now) {
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (!order.isRevisable()) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);
        }
        if (expectedVersion == null || !expectedVersion.equals(order.getVersion())) {
            throw new ShopBusinessException(ShopErrorCode.ORDER_REVISE_CONFLICT);
        }
        // 이미 있던 줄은 접수 때 스냅샷 유지(#1101), 자체 상품은 그 사이 중지됐어도 그대로 둘 수 있다(#1099)
        List<ShopOrderItem> items = support.buildItems(brandId, command.items(), order.getItems());
        ShopOrderIntake edit = new ShopOrderIntake(command.channel(), null, null, null, command.cardMessage(),
            command.vendorMemo(), command.internalMemo(), command.paymentTerms(), command.adjustmentAmount(),
            command.adjustmentReason(), null, command.deliveryTimeType(), command.deliveryTimeCustom(),
            command.cashReceiptType(), command.cashReceiptNumber());
        // 고객은 화면에서 고른 고객 그대로(#1144). 번호가 바뀌어도 번호로 다시 연결하지 않고, 연결 해제면 고객 없음
        Long customerBefore = order.getCustomerId();
        Long customerAfter = command.customerId();
        List<String> changes = new java.util.ArrayList<>(order.revise(command.toDetails(), items, edit, now));
        boolean customerChanged = !Objects.equals(customerAfter, customerBefore);
        if (changes.isEmpty() && !customerChanged) {
            return order;
        }
        if (customerChanged) {
            if (customerAfter == null) {
                order.unlinkCustomer();
                changes.add("고객 연결 해제");
            } else {
                ShopCustomer chosen = customerRepository.findByIdAndBrandId(customerAfter, brandId)
                    .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
                order.withCustomer(support.touch(chosen, now));
                changes.add("고객 연결");
            }
        }
        ShopOrder saved = orderRepository.save(order);
        ledger.sync(saved);
        audit.record(AuditEntry.of(AuditAction.ORDER_UPDATE, null, brandId, "ORDER", saved.getId(),
            saved.getOrderNo() + " 수정: " + String.join(", ", changes)));
        return saved;
    }
}

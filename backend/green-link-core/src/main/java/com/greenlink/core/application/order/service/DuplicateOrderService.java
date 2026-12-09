package com.greenlink.core.application.order.service;

import com.greenlink.core.application.order.dto.DuplicateCheckCommand;
import com.greenlink.core.application.order.dto.DuplicateOrderCandidate;
import com.greenlink.core.application.order.usecase.CheckDuplicateOrderUseCase;
import com.greenlink.core.application.orderhistory.usecase.RecordOrderHistoryUseCase;
import com.greenlink.core.domain.order.model.DuplicateOrderRule;
import com.greenlink.core.domain.order.model.Order;
import com.greenlink.core.domain.order.model.OrderItem;
import com.greenlink.core.domain.order.model.OrderSearchCondition;
import com.greenlink.core.domain.order.model.OrderStatus;
import com.greenlink.core.domain.order.port.OrderItemRepository;
import com.greenlink.core.domain.order.port.OrderRepository;
import com.greenlink.core.domain.orderhistory.model.OrderHistoryAction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class DuplicateOrderService implements CheckDuplicateOrderUseCase {

    static final int MAX_RESULTS = 5;
    private static final int DETAIL_MAX = 450;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final RecordOrderHistoryUseCase recordOrderHistoryUseCase;

    public DuplicateOrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                                 RecordOrderHistoryUseCase recordOrderHistoryUseCase) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.recordOrderHistoryUseCase = recordOrderHistoryUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DuplicateOrderCandidate> check(DuplicateCheckCommand cmd) {
        // 발주사가 정해지지 않으면 비교 범위가 없다(다른 발주사 주문은 절대 대상이 아님)
        if (cmd.orderingCompanyId() == null || cmd.deliveryDate() == null || cmd.deliveryDate().isBlank()) {
            return List.of();
        }
        List<Order> sameDay = orderRepository.search(new OrderSearchCondition(null, null, null, null, null,
                        cmd.deliveryDate(), cmd.deliveryDate(), cmd.orderingCompanyId(), null, null, null, false,
                        null, null, null, null, null, null, null, null, null)).stream()
                .filter(o -> Objects.equals(o.getOrderingCompanyId(), cmd.orderingCompanyId()))
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                .toList();
        if (sameDay.isEmpty()) {
            return List.of();
        }
        Map<Long, List<OrderItem>> items = orderItemRepository.findAllByOrderIds(sameDay.stream().map(Order::getId).toList());
        DuplicateOrderRule.Subject input = new DuplicateOrderRule.Subject(cmd.ordererPhone(), cmd.recipientName(),
                cmd.recipientPhone(), cmd.placeName(), cmd.address(), cmd.productIds(), cmd.productNames(), cmd.ribbonRight());
        return sameDay.stream()
                .map(o -> candidate(o, DuplicateOrderRule.match(input, subject(o, items.getOrDefault(o.getId(), List.of())))))
                .filter(c -> !c.matched().isEmpty())
                .sorted(Comparator.comparingInt((DuplicateOrderCandidate c) -> c.matched().size()).reversed()
                        .thenComparing(DuplicateOrderCandidate::id, Comparator.reverseOrder()))
                .limit(MAX_RESULTS)
                .toList();
    }

    @Override
    @Transactional
    public void recordIgnoredWarning(Long orderId, List<String> similarOrderNumbers) {
        if (similarOrderNumbers == null || similarOrderNumbers.isEmpty()) {
            return;
        }
        String detail = "비슷한 주문 경고 확인 후 등록 (비슷한 주문: " + String.join(", ", similarOrderNumbers) + ")";
        recordOrderHistoryUseCase.record(orderId, OrderHistoryAction.CREATED,
                detail.length() > DETAIL_MAX ? detail.substring(0, DETAIL_MAX) + "…)" : detail);
    }

    private static DuplicateOrderRule.Subject subject(Order o, List<OrderItem> items) {
        return new DuplicateOrderRule.Subject(o.getOrdererPhone(), o.getRecipientName(), o.getRecipientPhone(),
                o.getPlaceName(), o.getAddress(),
                items.stream().map(OrderItem::getProductId).filter(Objects::nonNull).toList(),
                items.isEmpty() ? List.of(o.getProductName()) : items.stream().map(OrderItem::getProductName).toList(),
                o.getRibbonRight());
    }

    private static DuplicateOrderCandidate candidate(Order o, List<DuplicateOrderRule.Field> matched) {
        return new DuplicateOrderCandidate(o.getId(), o.getOrderNumber(), o.getStatus().name(), o.getDeliveryDate(),
                o.getDeliveryTimeType(), o.getDeliveryTimeHour(), o.getDeliveryTimeMinute(), o.getDeliveryTimeCustom(),
                o.getRecipientName(), o.getPlaceName(), o.getAddress(), o.getProductName(), o.getRibbonRight(),
                matched.stream().map(DuplicateOrderRule.Field::label).toList());
    }
}

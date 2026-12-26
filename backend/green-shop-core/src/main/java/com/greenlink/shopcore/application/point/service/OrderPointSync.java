package com.greenlink.shopcore.application.point.service;

import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.point.model.OrderPointPlan;
import com.greenlink.shopcore.domain.point.model.OrderPointPlanner;
import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.model.PointTransactionType;
import com.greenlink.shopcore.domain.point.model.ProductPointSetting;
import com.greenlink.shopcore.domain.point.port.OrderPointPlanRepository;
import com.greenlink.shopcore.domain.point.port.PointSettingRepository;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository.OrderNet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 샵어드민 판매주문 포인트(#1207) — 장부(#1111)처럼 "있어야 할 적립"과 지금까지 기록의 차액만 쌓는다.
 * <ul>
 *   <li>주문 저장 직후({@link #afterOrderSaved}): 고객·줄·조정 금액이 바뀌었으면 예상 포인트를 다시 계산(스냅샷)하고 맞춘다</li>
 *   <li>입금 배분·해제·취소·선수금 사용 직후({@link #afterPayment}): 그 주문들을 맞춘다</li>
 * </ul>
 * 호출자 트랜잭션에서만(MANDATORY) — 주문·입금 저장이 롤백되면 포인트도 롤백. 같은 주문은 주문 행 잠금 + 잠금 읽기로
 * 한 번에 하나만 맞추고, dedup_key 유일 제약이 마지막 안전장치다. AI flower(PG) 주문은 기존 배송완료 적립(5%)을 쓴다.
 */
@Component
public class OrderPointSync {

    private static final Logger log = LoggerFactory.getLogger(OrderPointSync.class);

    private final OrderPointPlanRepository planRepository;
    private final PointSettingRepository settingRepository;
    private final ShopPointRepository pointRepository;
    private final ShopDepositRepository depositRepository;
    private final ShopOrderRepository orderRepository;
    private final Clock clock;

    public OrderPointSync(OrderPointPlanRepository planRepository, PointSettingRepository settingRepository,
                          ShopPointRepository pointRepository, ShopDepositRepository depositRepository,
                          ShopOrderRepository orderRepository, Clock clock) {
        this.planRepository = planRepository;
        this.settingRepository = settingRepository;
        this.pointRepository = pointRepository;
        this.depositRepository = depositRepository;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    /** 주문을 저장한 트랜잭션 안에서(주문 행은 이미 잠겨 있다) */
    @Transactional(propagation = Propagation.MANDATORY)
    public void afterOrderSaved(ShopOrder saved) {
        if (saved == null || saved.getId() == null || !plannable(saved) && planRepository.findByOrderId(saved.getId()).isEmpty()
            && pointRepository.orderNets(List.of(saved.getId())).isEmpty()) {
            return;
        }
        reconcile(saved, refreshPlan(saved));
    }

    /** 입금이 바뀐 주문들 — 주문을 id 순으로 잠그고 맞춘다 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void afterPayment(Long brandId, Collection<Long> orderIds) {
        if (orderIds == null) {
            return;
        }
        for (Long id : orderIds.stream().filter(Objects::nonNull).distinct().sorted().toList()) {
            ShopOrder order = orderRepository.findByIdForUpdate(id).filter(o -> brandId.equals(o.getBrandId())).orElse(null);
            if (order == null || !plannable(order)) {
                continue;
            }
            OrderPointPlan plan = planRepository.findByOrderId(id).orElseGet(() -> refreshPlan(order));
            reconcile(order, plan);
        }
    }

    /** 예상 포인트 다시 계산 — 고객·줄·조정 금액이 그대로면 저장해 둔 스냅샷(적립률을 나중에 바꿔도 소급 안 함) */
    OrderPointPlan refreshPlan(ShopOrder order) {
        boolean plannable = plannable(order);
        Long customerId = plannable ? order.getCustomerId() : null;
        List<OrderPointPlanner.Item> items = items(order);
        long adjustment = order.getIntake() == null ? 0 : order.getIntake().adjustmentAmount();
        Optional<OrderPointPlan> existing = planRepository.findByOrderId(order.getId());
        OrderPointPlan draft = OrderPointPlanner.plan(order.getId(), order.getBrandId(), customerId, items, adjustment,
            null, Map.of(), null);
        if (existing.isPresent() && existing.get().signature().equals(draft.signature())) {
            return existing.get();
        }
        // 이미 적립된 주문을 고치면 남은 줄은 적립 때 적용률 그대로
        boolean holding = pointRepository.orderNets(List.of(order.getId())).getOrDefault(order.getId(), 0L) > 0;
        Map<String, OrderPointPlan.Line> kept = holding && existing.isPresent()
            ? existing.get().lines().stream().collect(Collectors.toMap(OrderPointPlan.Line::key, Function.identity(), (a, b) -> a))
            : Map.of();
        Integer customerRate = customerId == null ? null : settingRepository.customerRate(order.getBrandId(), customerId);
        Integer brandRate = customerId == null || customerRate != null ? null : settingRepository.brandRate(order.getBrandId());
        List<Long> productIds = items.stream().map(OrderPointPlanner.Item::ownProductId).filter(Objects::nonNull).toList();
        Map<Long, ProductPointSetting> products = productIds.isEmpty() ? Map.of()
            : settingRepository.productSettings(order.getBrandId(), productIds);
        OrderPointPlan plan = OrderPointPlanner.plan(order.getId(), order.getBrandId(), customerId, items, adjustment,
            customerRate, brandRate, products, kept);
        return planRepository.save(plan);
    }

    /** 있어야 할 적립과 고객별 기록 합계의 차이만 쌓는다(고객이 바뀌었으면 이전 고객 몫은 취소) */
    void reconcile(ShopOrder order, OrderPointPlan plan) {
        List<OrderNet> nets = pointRepository.orderNetsForUpdate(order.getId());
        int seq = nets.stream().mapToInt(OrderNet::count).sum();
        Long customerId = order.getCustomerId();
        LocalDateTime now = LocalDateTime.now(clock);
        for (OrderNet n : nets) {
            if (!n.customerId().equals(customerId) && n.net() != 0) {
                write(order, n.customerId(), -n.net(), PointTransactionType.ORDER_EARN_CANCEL, ++seq, "주문 고객 변경", now);
            }
        }
        if (customerId == null) {
            return;
        }
        long current = nets.stream().filter(n -> n.customerId().equals(customerId)).mapToLong(OrderNet::net).sum();
        long sale = OrderLedger.expectedSale(order);
        long allocated = depositRepository.allocatedByOrder(List.of(order.getId())).getOrDefault(order.getId(), 0L);
        boolean eligible = plannable(order) && customerId.equals(plan.customerId());
        long target = OrderPointPlanner.target(plan.expectedPoints(), eligible, sale, allocated, current > 0);
        long delta = target - current;
        if (delta == 0) {
            return;
        }
        PointTransactionType type;
        String reason;
        if (current == 0) {
            type = PointTransactionType.ORDER_EARN;
            reason = "전액 입금 적립";
        } else if (target == 0) {
            type = PointTransactionType.ORDER_EARN_CANCEL;
            reason = order.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED ? "주문 취소" : "입금 취소·해제";
        } else {
            type = PointTransactionType.ORDER_EARN_ADJUST;
            reason = allocated >= sale ? "전액 입금 기준 차액(금액 변경·재입금)" : "입금 일부 해제·미수";
        }
        write(order, customerId, delta, type, ++seq, reason, now);
    }

    private void write(ShopOrder order, Long customerId, long delta, PointTransactionType type, int seq, String reason,
                       LocalDateTime now) {
        long balance = pointRepository.add(customerId, delta);
        pointRepository.append(PointTransaction.order(order.getBrandId(), customerId, type, delta, balance, order.getId(),
            order.getOrderNo(), seq, reason, now));
        log.info("shop.point.order orderNo={} customerId={} type={} delta={}", order.getOrderNo(), customerId, type, delta);
    }

    /** 직원 접수 주문(AI flower 아님)이고 고객이 있다 */
    static boolean plannable(ShopOrder order) {
        return order.getCustomerId() != null && order.getIntake() != null
            && order.getIntake().channel() != OrderChannel.AI_FLOWER;
    }

    static List<OrderPointPlanner.Item> items(ShopOrder order) {
        List<ShopOrderItem> src = order.getItems() == null ? List.of() : order.getItems();
        List<String> keys = OrderPointPlanner.keys(src.stream().map(OrderPointSync::rawKey).toList());
        java.util.ArrayList<OrderPointPlanner.Item> out = new java.util.ArrayList<>(src.size());
        for (int i = 0; i < src.size(); i++) {
            ShopOrderItem it = src.get(i);
            out.add(new OrderPointPlanner.Item(keys.get(i), it.getName(), it.getOwnProductId(), it.getLineAmount()));
        }
        return out;
    }

    static String rawKey(ShopOrderItem it) {
        if (it.getOwnProductId() != null) {
            return "own:" + it.getOwnProductId();
        }
        if (it.getSaleSettingId() != null) {
            return "set:" + it.getSaleSettingId();
        }
        return "dir:" + it.getName() + "|" + (it.getSpec() == null ? "" : it.getSpec());
    }
}

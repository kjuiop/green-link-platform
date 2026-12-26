package com.greenlink.shopcore.domain.point.port;

import com.greenlink.shopcore.domain.point.model.OrderPointPlan;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** 주문 예상 포인트 스냅샷(#1207) — 주문당 1행 */
public interface OrderPointPlanRepository {

    Optional<OrderPointPlan> findByOrderId(Long orderId);

    Map<Long, Long> expectedByOrder(Collection<Long> orderIds);

    OrderPointPlan save(OrderPointPlan plan);
}

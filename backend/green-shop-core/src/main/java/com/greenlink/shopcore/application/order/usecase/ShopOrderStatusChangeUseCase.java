package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.audit.dto.OrderHistoryEntry;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;

import java.util.List;

/** 고객 주문 상태 변경·이력(#1091) */
public interface ShopOrderStatusChangeUseCase {
    /** reason: 취소일 때 필수(1~100자), 그 외에는 무시 */
    ShopOrder change(ManagementActor actor, Long brandId, Long orderId, ShopOrderStatusChange change, String reason);

    /** 이 주문의 감사 로그(접수·확인·상태 변경·재발주), 시간순 */
    List<OrderHistoryEntry> history(ManagementActor actor, Long brandId, Long orderId);
}

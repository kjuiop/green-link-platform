package com.greenlink.shopcore.application.point.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.point.dto.PointSummary;

/** shop-admin 고객 포인트: 조회·지급·차감(고객 관리와 같은 브랜드 접근 규칙) */
public interface ShopPointManagementUseCase {
    PointSummary history(ManagementActor actor, Long brandId, Long customerId);

    /** amount: +지급 / −차감, reason 필수 */
    PointSummary adjust(ManagementActor actor, Long brandId, Long customerId, long amount, String reason);
}

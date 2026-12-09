package com.greenlink.shopcore.application.order.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.VendorCandidate;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.util.List;

/** 온우림에서 수주거절된 주문을 다른 수주사로 다시 발주(#1072). 권한은 브랜드 접근 + 메뉴 API 경로. */
public interface ShopOrderReassignUseCase {

    List<VendorCandidate> candidates(ManagementActor actor, Long brandId, Long orderId);

    /** expectedTotalAmount: 관리자가 목록에서 본 금액(온우림에서 바뀌었으면 거절). 성공하면 진행 상태를 바로 반영한 주문. */
    ShopOrder reassign(ManagementActor actor, Long brandId, Long orderId, Long vendorCompanyId, long expectedTotalAmount);
}

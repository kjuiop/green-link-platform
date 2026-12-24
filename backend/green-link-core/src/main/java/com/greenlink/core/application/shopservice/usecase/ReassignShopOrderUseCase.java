package com.greenlink.core.application.shopservice.usecase;

import com.greenlink.core.application.shopservice.dto.ShopOrderResult;
import com.greenlink.core.application.shopservice.dto.ShopVendorCandidate;

import java.util.List;

/** 수주거절된 shop 주문을 같은 주문 그대로 다른 수주업체로 다시 발주한다(#1072). */
public interface ReassignShopOrderUseCase {

    /** 배송 지역에서 주문의 모든 상품(같은 기본 상품)을 받을 수 있는 수주업체. 지금 수주업체 제외, 금액 오름차순. */
    List<ShopVendorCandidate> candidates(String externalRef, String sido, String sigungu);

    /**
     * 거절 상태일 때만. 상품을 그 수주업체의 같은 기본 상품으로 바꾸고 발주대기로 되돌린다(이력·포인트는 화면 수정과 같은 경로).
     * expectedTotalAmount 가 지금 계산과 다르면 PRICE_CHANGED, 포인트가 부족하면 POINT_001 — 둘 다 아무것도 바뀌지 않는다.
     */
    ShopOrderResult reassign(String externalRef, Long vendorCompanyId, long expectedTotalAmount, String sido, String sigungu);
}

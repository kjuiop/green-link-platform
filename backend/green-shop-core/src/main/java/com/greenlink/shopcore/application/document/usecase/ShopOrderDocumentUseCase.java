package com.greenlink.shopcore.application.document.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.document.dto.OrderDocumentView;

/** 주문 거래명세표·간이영수증(#1129, 명세 7.5 P0) */
public interface ShopOrderDocumentUseCase {

    /** 거래명세표: 상품·조정·합계(장부 매출) */
    OrderDocumentView statement(ManagementActor actor, Long brandId, Long orderId);

    /** 간이영수증: 확인된(유효) 입금만. 없으면 409 DOCUMENT_NO_CONFIRMED_DEPOSIT */
    OrderDocumentView simpleReceipt(ManagementActor actor, Long brandId, Long orderId);
}

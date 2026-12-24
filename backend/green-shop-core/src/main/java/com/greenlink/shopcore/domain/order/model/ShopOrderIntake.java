package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/**
 * 접수 정보. 직원이 shop-admin 에서 받은 주문에만 값이 있고 AI flower 주문은 {@link #aiFlower()}.
 * vendorMemo 는 발주 때 수주사에게, internalMemo 는 shop 안에서만(온우림에 보내지 않는다).
 */
public record ShopOrderIntake(OrderChannel channel, Long receivedByAdminId, String receivedByName,
                              LocalDateTime eventAt, String cardMessage, String vendorMemo, String internalMemo,
                              PaymentTerms paymentTerms, long adjustmentAmount, String adjustmentReason,
                              String idempotencyKey) {

    public static ShopOrderIntake aiFlower() {
        return new ShopOrderIntake(OrderChannel.AI_FLOWER, null, null, null, null, null, null, null, 0, null, null);
    }
}

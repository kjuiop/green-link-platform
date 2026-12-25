package com.greenlink.shopcore.domain.order.model;

import com.greenlink.shopcore.domain.customer.model.CashReceiptType;

import java.time.LocalDateTime;

/**
 * 접수 정보. 직원이 shop-admin 에서 받은 주문에만 값이 있고 AI flower 주문은 {@link #aiFlower()}.
 * vendorMemo 는 발주 때 수주사에게, internalMemo 는 shop 안에서만(온우림에 보내지 않는다).
 * deliveryTimeType·deliveryTimeCustom(#1152): 배송시간 형식(null = 까지)과 직접입력 문구.
 * cashReceiptType·cashReceiptNumber(#1152): 결제조건이 현금영수증일 때만. 발급 연동 없이 표시·저장만.
 */
public record ShopOrderIntake(OrderChannel channel, Long receivedByAdminId, String receivedByName,
                              LocalDateTime eventAt, String cardMessage, String vendorMemo, String internalMemo,
                              PaymentTerms paymentTerms, long adjustmentAmount, String adjustmentReason,
                              String idempotencyKey, DeliveryTimeType deliveryTimeType, String deliveryTimeCustom,
                              CashReceiptType cashReceiptType, String cashReceiptNumber) {

    /** 배송시간 형식·현금영수증 없이(까지, 현금영수증 정보 없음) */
    public ShopOrderIntake(OrderChannel channel, Long receivedByAdminId, String receivedByName,
                           LocalDateTime eventAt, String cardMessage, String vendorMemo, String internalMemo,
                           PaymentTerms paymentTerms, long adjustmentAmount, String adjustmentReason,
                           String idempotencyKey) {
        this(channel, receivedByAdminId, receivedByName, eventAt, cardMessage, vendorMemo, internalMemo, paymentTerms,
            adjustmentAmount, adjustmentReason, idempotencyKey, null, null, null, null);
    }

    public static ShopOrderIntake aiFlower() {
        return new ShopOrderIntake(OrderChannel.AI_FLOWER, null, null, null, null, null, null, null, 0, null, null);
    }

    /** 저장된 형식(없으면 까지) */
    public DeliveryTimeType timeType() {
        return DeliveryTimeType.orDefault(deliveryTimeType);
    }
}

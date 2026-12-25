package com.greenlink.shopcore.application.order.dto;

import com.greenlink.shopcore.domain.customer.model.CashReceiptType;
import com.greenlink.shopcore.domain.order.model.DeliveryTimeType;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 직원 주문 접수(shop-admin). customerId 는 고객을 골랐을 때만(같은 브랜드 고객이어야 한다).
 * duplicateAcknowledged: 비슷한 주문 경고를 보고 계속 접수(#1083). false 면 비슷한 주문이 있을 때 저장하지 않는다.
 * 상품 줄은 saleSettingId 가 있으면 판매 설정 상품(unitPrice 가 null 이면 지금 판매가), ownProductId 가 있으면 자체 상품(같음),
 * 둘 다 없으면 직접 입력(name·unitPrice 필수).
 * eventAt 은 쓰지 않는다(#1152) — 예식·행사 시각은 배송시간 형식으로 서버가 정한다.
 */
public record ReceiveOrderCommand(OrderChannel channel, Long customerId,
                                  String ordererName, String ordererPhone,
                                  String eventKind, LocalDateTime eventAt,
                                  LocalDateTime deliveryAt, String placeName,
                                  String deliveryAddress, String deliveryAddressDetail,
                                  String sido, String sigungu,
                                  String receiverName, String receiverPhone,
                                  String ribbonLeft, String ribbonRight, String cardMessage,
                                  String memo, String vendorMemo, String internalMemo,
                                  PaymentTerms paymentTerms, long adjustmentAmount, String adjustmentReason,
                                  List<Line> items, boolean duplicateAcknowledged,
                                  DeliveryTimeType deliveryTimeType, String deliveryTimeCustom,
                                  CashReceiptType cashReceiptType, String cashReceiptNumber) {

    /** 배송시간 형식·현금영수증 없이(까지) */
    public ReceiveOrderCommand(OrderChannel channel, Long customerId, String ordererName, String ordererPhone,
                               String eventKind, LocalDateTime eventAt, LocalDateTime deliveryAt, String placeName,
                               String deliveryAddress, String deliveryAddressDetail, String sido, String sigungu,
                               String receiverName, String receiverPhone, String ribbonLeft, String ribbonRight,
                               String cardMessage, String memo, String vendorMemo, String internalMemo,
                               PaymentTerms paymentTerms, long adjustmentAmount, String adjustmentReason,
                               List<Line> items, boolean duplicateAcknowledged) {
        this(channel, customerId, ordererName, ordererPhone, eventKind, eventAt, deliveryAt, placeName, deliveryAddress,
            deliveryAddressDetail, sido, sigungu, receiverName, receiverPhone, ribbonLeft, ribbonRight, cardMessage, memo,
            vendorMemo, internalMemo, paymentTerms, adjustmentAmount, adjustmentReason, items, duplicateAcknowledged,
            null, null, null, null);
    }

    /** ownProductId(#1099): 자체 상품 줄. saleSettingId 와 함께 오면 거부 */
    public record Line(Long saleSettingId, String name, String spec, int quantity, Long unitPrice, Long ownProductId) {
        public Line(Long saleSettingId, String name, String spec, int quantity, Long unitPrice) {
            this(saleSettingId, name, spec, quantity, unitPrice, null);
        }

        public boolean isDirect() {
            return saleSettingId == null;
        }

        public boolean isOwn() {
            return ownProductId != null;
        }
    }

    public ShopOrderDetails toDetails() {
        return new ShopOrderDetails(ordererName, ordererPhone, receiverName, receiverPhone, deliveryAddress,
            deliveryAddressDetail, deliveryAt, ribbonLeft, ribbonRight, placeName, sido, sigungu, eventKind, memo);
    }
}

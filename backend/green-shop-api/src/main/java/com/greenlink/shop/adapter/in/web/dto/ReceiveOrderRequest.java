package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.order.dto.ReceiveOrderCommand;
import com.greenlink.shopcore.domain.customer.model.CashReceiptType;
import com.greenlink.shopcore.domain.order.model.DeliveryTimeType;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 직원 주문 접수(#1079)·수정(#1093) 요청. 값 검증은 도메인(ShopOrder.receive·revise)이 한다 — 여기는 형태만.
 * eventAt 은 쓰지 않는다(#1152, 예식·행사 시각은 배송시간 형식으로). deliveryTimeType 이 없으면 까지.
 * version: 수정 때만 — 화면이 연 시점의 주문 버전. duplicateAcknowledged: 접수 때만.
 */
public record ReceiveOrderRequest(@NotNull OrderChannel channel, Long customerId,
                                  String ordererName, String ordererPhone,
                                  String eventKind, LocalDateTime eventAt,
                                  LocalDateTime deliveryAt, String placeName,
                                  String deliveryAddress, String deliveryAddressDetail,
                                  String sido, String sigungu,
                                  String receiverName, String receiverPhone,
                                  String ribbonLeft, String ribbonRight, String cardMessage,
                                  String memo, String vendorMemo, String internalMemo,
                                  PaymentTerms paymentTerms, Long adjustmentAmount, String adjustmentReason,
                                  @NotEmpty @Size(max = 10) List<@Valid @NotNull Line> items,
                                  Boolean duplicateAcknowledged, Long version,
                                  DeliveryTimeType deliveryTimeType, String deliveryTimeCustom,
                                  CashReceiptType cashReceiptType, String cashReceiptNumber) {

    public record Line(Long saleSettingId, String name, String spec, int quantity, Long unitPrice, Long ownProductId) {}

    public ReceiveOrderCommand toCommand() {
        return new ReceiveOrderCommand(channel, customerId, ordererName, ordererPhone, eventKind, eventAt, deliveryAt,
            placeName, deliveryAddress, deliveryAddressDetail, sido, sigungu, receiverName, receiverPhone, ribbonLeft,
            ribbonRight, cardMessage, memo, vendorMemo, internalMemo, paymentTerms,
            adjustmentAmount == null ? 0 : adjustmentAmount, adjustmentReason,
            items.stream().map(l -> new ReceiveOrderCommand.Line(l.saleSettingId(), l.name(), l.spec(), l.quantity(),
                l.unitPrice(), l.ownProductId())).toList(), Boolean.TRUE.equals(duplicateAcknowledged),
            deliveryTimeType, deliveryTimeCustom, cashReceiptType, cashReceiptNumber);
    }
}

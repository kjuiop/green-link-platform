package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;

import java.time.LocalDateTime;
import java.util.List;

/** 운영자용 주문 상세. 문의·배송 처리를 위해 연락처와 원가를 포함하고, 회사·수주사 식별자는 내려주지 않는다. */
public record AdminOrderDetailResponse(Long id, String orderNo, String status, long totalAmount,
                                       LocalDateTime createdAt, LocalDateTime expiresAt, LocalDateTime deliveryAt,
                                       String ordererName, String ordererPhone, String receiverName,
                                       String receiverPhone, String deliveryAddress, String deliveryAddressDetail,
                                       String ribbonLeft, String ribbonRight, String placeName, String sido,
                                       String sigungu, String eventKind, String memo, List<Item> items,
                                       LocalDateTime paidAt, String onurimOrderNumber, int orderAttempts,
                                       LocalDateTime nextAttemptAt, String orderFailReason, boolean testPaymentEnabled,
                                       String onurimStatus, LocalDateTime onurimAcceptedAt,
                                       LocalDateTime onurimCompletedAt, LocalDateTime onurimCheckedAt,
                                       String onurimVendorName, boolean delayed, Payment payment,
                                       String orderStatus, boolean unchecked, LocalDateTime checkedAt,
                                       String checkedByName, Intake intake, Long customerId,
                                       /** 수정 때 돌려보낼 주문 버전(#1093) */ Long version) {

    /** 접수 정보(#1079). AI flower 주문은 channel=AI_FLOWER 외 대부분 null. internalMemo 는 shop 관리자에게만 */
    public record Intake(String channel, String receivedByName, LocalDateTime eventAt, String cardMessage,
                         String vendorMemo, String internalMemo, String paymentTerms, long adjustmentAmount,
                         String adjustmentReason, String deliveryTimeType, String deliveryTimeCustom,
                         String cashReceiptType, String cashReceiptNumber) {
        static Intake from(com.greenlink.shopcore.domain.order.model.ShopOrderIntake i) {
            return new Intake(i.channel().name(), i.receivedByName(), i.eventAt(), i.cardMessage(), i.vendorMemo(),
                i.internalMemo(), i.paymentTerms() == null ? null : i.paymentTerms().name(), i.adjustmentAmount(),
                i.adjustmentReason(), i.timeType().name(), i.deliveryTimeCustom(),
                i.cashReceiptType() == null ? null : i.cashReceiptType().name(), i.cashReceiptNumber());
        }
    }

    /** 결제 승인 정보. 테스트 결제·결제 전이면 null. 결제 키는 토스 상점관리자 조회용으로 앞부분만 */
    public record Payment(String provider, String method, long amount, LocalDateTime approvedAt, String paymentKeyHint) {
        static Payment from(com.greenlink.shopcore.domain.order.model.ShopOrderPayment p) {
            if (p == null) {
                return null;
            }
            String key = p.paymentKey();
            return new Payment(p.provider(), p.method(), p.amount(), p.approvedAt(),
                key == null ? null : (key.length() <= 12 ? key : key.substring(0, 12) + "…"));
        }
    }

    /**
     * onurimPrice·vendorName·onurimProductId 는 직접 입력·자체 상품이면 발주 전까지 null(발주 확정 때 매핑, #1107).
     * ownProductId 는 자체 상품 줄(#1099). id 는 발주 확정 때 줄을 가리키는 값.
     */
    public record Item(String name, String spec, boolean direct, String vendorName, int quantity, long unitPrice,
                       Long onurimPrice, long lineAmount, Long saleSettingId, Long ownProductId, Long id,
                       Long onurimProductId) {
        static Item from(ShopOrderItem i) {
            return new Item(i.getName(), i.getSpec(), i.isDirect(), i.getVendorName(), i.getQuantity(), i.getUnitPrice(),
                i.getOnurimPrice(), i.getLineAmount(), i.getSaleSettingId(), i.getOwnProductId(), i.getId(),
                i.getOnurimProductId());
        }
    }

    /** testPaymentEnabled: 이 서버에서 [결제 완료로 처리(테스트)] 를 쓸 수 있는지(dev 만 true). */
    public static AdminOrderDetailResponse from(ShopOrder o, boolean testPaymentEnabled, LocalDateTime now) {
        var d = o.getDetails();
        var h = o.getHandOff();
        return new AdminOrderDetailResponse(o.getId(), o.getOrderNo(), o.getStatus().name(), o.getTotalAmount(),
            o.getCreatedAt(), o.getExpiresAt(), d.deliveryAt(), d.ordererName(), d.ordererPhone(), d.receiverName(),
            d.receiverPhone(), d.deliveryAddress(), d.deliveryAddressDetail(), d.ribbonLeft(), d.ribbonRight(),
            d.placeName(), d.sido(), d.sigungu(), d.eventKind(), d.memo(),
            o.getItems().stream().map(Item::from).toList(),
            h.paidAt(), h.onurimOrderNumber(), h.attempts(), h.nextAttemptAt(), h.failReason(), testPaymentEnabled,
            o.getProgress().status(), o.getProgress().acceptedAt(), o.getProgress().completedAt(),
            o.getProgress().checkedAt(), o.getProgress().vendorName(), o.isDelayed(now), Payment.from(o.getPayment()),
            o.getOrderStatus().name(), o.isUnchecked(), o.getCheckedAt(), o.getCheckedByName(), Intake.from(o.getIntake()),
            o.getCustomerId(), o.getVersion());
    }
}

package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;

import java.time.LocalDateTime;
import java.util.List;

/** 고객에게 내려주는 주문 정보. 회사·원가·수주사 식별자와 전화번호는 포함하지 않는다. */
public record OrderResponse(String orderNo, String status, long totalAmount, LocalDateTime expiresAt,
                            LocalDateTime createdAt, LocalDateTime deliveryAt, String receiverName,
                            String deliveryAddress, String deliveryAddressDetail,
                            String ribbonLeft, String ribbonRight, String ordererName, String placeName,
                            String sido, String sigungu, String eventKind, String memo, List<Item> items,
                            String progress, LocalDateTime acceptedAt, LocalDateTime completedAt) {

    public record Item(String name, String vendorName, int quantity, long unitPrice, long lineAmount) {
        static Item from(ShopOrderItem i) {
            return new Item(i.getName(), i.getVendorName(), i.getQuantity(), i.getUnitPrice(), i.getLineAmount());
        }
    }

    public static OrderResponse from(ShopOrder o) {
        var d = o.getDetails();
        return new OrderResponse(o.getOrderNo(), o.getStatus().name(), o.getTotalAmount(), o.getExpiresAt(),
            o.getCreatedAt(), d.deliveryAt(), d.receiverName(), d.deliveryAddress(), d.deliveryAddressDetail(),
            d.ribbonLeft(), d.ribbonRight(), d.ordererName(), d.placeName(), d.sido(), d.sigungu(), d.eventKind(),
            d.memo(), o.getItems().stream().map(Item::from).toList(),
            // 진행 단계만(거절·취소·발주 실패는 CHECKING). 온우림 주문번호·사유는 내리지 않는다
            o.customerProgress().name(), o.getProgress().acceptedAt(), o.getProgress().completedAt());
    }
}

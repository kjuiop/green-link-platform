package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.document.dto.OrderDocumentView;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 거래명세표·간이영수증 응답(#1129). 공급자는 청구서(#1121)와 같은 모양 */
public record OrderDocumentResponse(Supplier supplier, Buyer buyer, String orderNo, LocalDate issuedOn,
                                    LocalDateTime deliveryAt, String placeName, String receiverName, List<Item> items,
                                    long adjustmentAmount, String adjustmentReason, long saleTotal,
                                    List<Payment> payments, long paidTotal, String deliveryTimeType,
                                    String deliveryTimeCustom) {

    public record Supplier(String brandName, String businessName, String ownerName, String bizNo, String address,
                           String phone) {}

    /** customerId 가 없으면 주문자 */
    public record Buyer(Long customerId, String name, String phone, String companyName, String bizNo) {}

    public record Item(String name, String spec, int quantity, long unitPrice, long lineAmount) {}

    /** method: CASH·TRANSFER·CARD·OTHER */
    public record Payment(LocalDate receivedOn, String method, long amount) {}

    public static OrderDocumentResponse from(OrderDocumentView v) {
        BrandBusinessInfo s = v.supplier();
        CustomerProfile p = v.buyer().profile();
        return new OrderDocumentResponse(
            new Supplier(v.brandName(), s.businessName(), s.ownerName(), s.bizNo(), s.address(), s.phone()),
            new Buyer(v.buyer().customerId(), v.buyer().name(), v.buyer().phone(),
                p == null ? null : p.companyName(), p == null ? null : p.bizNo()),
            v.orderNo(), v.issuedOn(), v.deliveryAt(), v.placeName(), v.receiverName(),
            v.items().stream().map(i -> new Item(i.name(), i.spec(), i.quantity(), i.unitPrice(), i.lineAmount()))
                .toList(),
            v.adjustmentAmount(), v.adjustmentReason(), v.saleTotal(),
            v.payments().stream().map(x -> new Payment(x.receivedOn(), x.method().name(), x.amount())).toList(),
            v.paidTotal(), v.deliveryTimeType() == null ? null : v.deliveryTimeType().name(), v.deliveryTimeCustom());
    }
}

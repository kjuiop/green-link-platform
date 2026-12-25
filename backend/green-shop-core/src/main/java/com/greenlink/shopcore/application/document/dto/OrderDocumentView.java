package com.greenlink.shopcore.application.document.dto;

import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.deposit.model.DepositMethod;
import com.greenlink.shopcore.domain.order.model.DeliveryTimeType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 주문 한 건의 거래명세표·간이영수증 내용(#1129). 금액은 새로 만들지 않는다 —
 * deliveryTimeType(#1152): 배송시간 형식 — 시각 없는 형식이면 날짜만 보인다.
 * saleTotal = 장부 매출, paidTotal = 유효 입금 배분 합(간이영수증만, 거래명세표는 0·빈 목록).
 */
public record OrderDocumentView(String brandName, BrandBusinessInfo supplier, Buyer buyer, String orderNo,
                                LocalDate issuedOn, LocalDateTime deliveryAt, String placeName, String receiverName,
                                List<Item> items, long adjustmentAmount, String adjustmentReason, long saleTotal,
                                List<Payment> payments, long paidTotal, DeliveryTimeType deliveryTimeType,
                                String deliveryTimeCustom) {

    /** 받는 쪽: 연결된 고객, 없으면 주문자(customerId·profile null) */
    public record Buyer(Long customerId, String name, String phone, CustomerProfile profile) {}

    public record Item(String name, String spec, int quantity, long unitPrice, long lineAmount) {}

    public record Payment(LocalDate receivedOn, DepositMethod method, long amount) {}
}

package com.greenlink.shopcore.application.order.dto;

import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.RecentPrices;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 신규 주문 팝업에서 고른 고객의 거래 정보(#1097, 명세 4.2). recentOrders: 상태와 관계없이 최근 10건,
 * recentPrices: 결제대기·만료·취소를 뺀 상품별 최근 판매가(참고값).
 */
public record IntakeCustomerContext(Long customerId, String segment, String companyName, PaymentTerms paymentTerms,
                                    String memo, List<RecentOrder> recentOrders,
                                    List<RecentPrices.Price> recentPrices) {

    public record RecentOrder(Long id, String orderNo, LocalDateTime createdAt, LocalDateTime deliveryAt,
                              String itemSummary, long totalAmount, String status, String orderStatus) {}
}

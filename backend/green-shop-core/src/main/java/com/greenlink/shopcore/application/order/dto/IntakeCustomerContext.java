package com.greenlink.shopcore.application.order.dto;

import com.greenlink.shopcore.domain.customer.model.CashReceiptType;
import com.greenlink.shopcore.domain.customer.model.SenderSuggestion;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.RecentPrices;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 신규 주문 팝업에서 고른 고객의 거래 정보(#1097, 명세 4.2). recentOrders: 상태와 관계없이 최근 10건,
 * recentPrices: 결제대기·만료·취소를 뺀 상품별 최근 판매가(참고값). senders: 주문자 추천(#1142, 등록 연락처 + 지난 주문자).
 * cashReceiptType·cashReceiptNumber: 고객 기본 현금영수증(#1152) — 주문 결제조건이 현금영수증일 때 기본값으로 제안.
 */
public record IntakeCustomerContext(Long customerId, String customerName, String segment, String companyName, PaymentTerms paymentTerms,
                                    String memo, List<RecentOrder> recentOrders,
                                    List<RecentPrices.Price> recentPrices, List<SenderSuggestion> senders,
                                    CashReceiptType cashReceiptType, String cashReceiptNumber) {

    public record RecentOrder(Long id, String orderNo, LocalDateTime createdAt, LocalDateTime deliveryAt,
                              String itemSummary, long totalAmount, String status, String orderStatus) {}
}

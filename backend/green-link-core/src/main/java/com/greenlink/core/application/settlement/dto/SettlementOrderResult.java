package com.greenlink.core.application.settlement.dto;

import com.greenlink.core.domain.company.model.Company;
import com.greenlink.core.domain.settlement.port.SettlementQueryPort;

public record SettlementOrderResult(
        Long orderId,
        String orderNumber,
        String counterpartCompanyName,
        String productName,
        String placeName,
        String ordererName,
        String deliveredAt,
        long orderAmount,
        Long extraCost,
        String orderingFeeDiscountType,
        long orderingDiscountAmount,
        long orderingSettlementAmount,
        Long vendorFee,
        long adjustAmount
) {
    public long totalAmount() {
        return orderAmount + (extraCost != null ? extraCost : 0L) + adjustAmount;
    }

    /** 수주사 행은 총액 − 수수료, 발주사 행(vendorFee 숨김)은 할인 반영된 정산액. */
    public long settlementAmount() {
        return vendorFee != null ? totalAmount() - vendorFee : orderingSettlementAmount;
    }

    public static SettlementOrderResult forVendor(SettlementQueryPort.OrderSettlementRaw r, String counterpartName) {
        long total = r.orderAmount() + (r.extraCost() != null ? r.extraCost() : 0L) + r.adjustAmount();
        return new SettlementOrderResult(
                r.orderId(), r.orderNumber(), counterpartName,
                r.productName(), r.placeName(), r.ordererName(), r.completedAt(),
                r.orderAmount(), r.extraCost(),
                "NONE", 0L, total, r.vendorFee(), r.adjustAmount());
    }

    public static SettlementOrderResult forOrdering(SettlementQueryPort.OrderSettlementRaw r, String counterpartName, Company orderingCompany) {
        long total = r.orderAmount() + (r.extraCost() != null ? r.extraCost() : 0L) + r.adjustAmount();
        long vendorFee = r.vendorFee() != null ? r.vendorFee() : 0L;
        long discount = orderingCompany.calcOrderingDiscount(vendorFee);
        return new SettlementOrderResult(
                r.orderId(), r.orderNumber(), counterpartName,
                r.productName(), r.placeName(), r.ordererName(), r.completedAt(),
                r.orderAmount(), r.extraCost(),
                orderingCompany.getOrderingFeeDiscountType().name(), discount, total - discount, null, r.adjustAmount());
    }
}

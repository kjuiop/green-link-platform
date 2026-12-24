package com.greenlink.shopcore.application.deposit.dto;

import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * 월말 청구서(#1121, T-024). 금액은 새로 만들지 않고 장부 매출·유효 배분에서 그대로 온다 —
 * saleTotal − allocatedTotal = outstandingTotal = 주문별 미수 합.
 * 주문은 첫 매출 기록일(bookedOn)이 month 안인 것만(한 주문이 두 달에 걸쳐 나오지 않게), 금액은 조회 시점 현재 값.
 */
public record InvoiceView(YearMonth month, String brandName, BrandBusinessInfo supplier, Customer customer,
                          List<Order> orders, long saleTotal, long allocatedTotal, long outstandingTotal) {

    public record Customer(Long id, String name, String phone, CustomerProfile profile) {}

    public record Order(Long orderId, String orderNo, LocalDate bookedOn, LocalDateTime deliveryAt, String placeName,
                        String receiverName, List<Item> items, long adjustmentAmount, String adjustmentReason,
                        long sale, long allocated, long outstanding) {}

    public record Item(String name, String spec, int quantity, long unitPrice, long lineAmount) {}
}

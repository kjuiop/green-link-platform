package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 월말 청구서 응답(#1121) */
public record InvoiceResponse(String month, Supplier supplier, Customer customer, List<Order> orders, long saleTotal,
                              long allocatedTotal, long outstandingTotal) {

    /** empty: 상호·사업자번호가 없어 입력 안내를 띄운다 */
    public record Supplier(String brandName, String businessName, String ownerName, String bizNo, String address,
                           String phone, String bankName, String bankAccount, String accountHolder, boolean empty) {}

    /** address: 사업장 주소+상세주소 한 줄(#1138) */
    @SuppressWarnings("java:S107")
    public record Customer(Long id, String name, String phone, String companyName, String contactName, String bizNo,
                           String email, String paymentTerms, String address, String bizType, String bizItem) {}

    public record Order(Long orderId, String orderNo, LocalDate bookedOn, LocalDateTime deliveryAt, String placeName,
                        String receiverName, List<Item> items, long adjustmentAmount, String adjustmentReason,
                        long sale, long allocated, long outstanding) {}

    public record Item(String name, String spec, int quantity, long unitPrice, long lineAmount) {}

    public static InvoiceResponse from(InvoiceView v) {
        BrandBusinessInfo s = v.supplier();
        CustomerProfile p = v.customer().profile();
        return new InvoiceResponse(v.month().toString(),
            new Supplier(v.brandName(), s.businessName(), s.ownerName(), s.bizNo(), s.address(), s.phone(),
                s.bankName(), s.bankAccount(), s.accountHolder(), s.isEmpty()),
            new Customer(v.customer().id(), v.customer().name(), v.customer().phone(),
                p == null ? null : p.companyName(), p == null ? null : p.contactName(), p == null ? null : p.bizNo(),
                p == null ? null : p.email(), p == null || p.paymentTerms() == null ? null : p.paymentTerms().name(),
                p == null ? null : address(p), p == null ? null : p.bizType(), p == null ? null : p.bizItem()),
            v.orders().stream().map(o -> new Order(o.orderId(), o.orderNo(), o.bookedOn(), o.deliveryAt(),
                o.placeName(), o.receiverName(),
                o.items().stream().map(i -> new Item(i.name(), i.spec(), i.quantity(), i.unitPrice(), i.lineAmount()))
                    .toList(),
                o.adjustmentAmount(), o.adjustmentReason(), o.sale(), o.allocated(), o.outstanding())).toList(),
            v.saleTotal(), v.allocatedTotal(), v.outstandingTotal());
    }

    private static String address(CustomerProfile p) {
        if (p.bizAddress() == null) {
            return p.bizAddressDetail();
        }
        return p.bizAddressDetail() == null ? p.bizAddress() : p.bizAddress() + " " + p.bizAddressDetail();
    }
}

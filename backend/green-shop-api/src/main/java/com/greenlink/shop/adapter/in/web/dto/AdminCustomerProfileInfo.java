package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.time.LocalDateTime;

/** 고객 거래처 정보(#1095, #1138). enum 값은 이름(없으면 null) */
@SuppressWarnings("java:S107")
public record AdminCustomerProfileInfo(String segment, String companyName, String contactName, String bizNo,
                                       String email, String paymentTerms, String postalCode, String bizAddress,
                                       String bizAddressDetail, String bizType, String bizItem,
                                       String cashReceiptType, String cashReceiptNumber, String updatedByName,
                                       LocalDateTime updatedAt) {

    static AdminCustomerProfileInfo from(ShopCustomer c) {
        CustomerProfile p = c.getProfile();
        return new AdminCustomerProfileInfo(p.segment().name(), p.companyName(), p.contactName(), p.bizNo(),
            p.email(), p.paymentTerms() == null ? null : p.paymentTerms().name(), p.postalCode(), p.bizAddress(),
            p.bizAddressDetail(), p.bizType(), p.bizItem(),
            p.cashReceiptType() == null ? null : p.cashReceiptType().name(), p.cashReceiptNumber(),
            c.getProfileUpdatedByName(), c.getProfileUpdatedAt());
    }
}

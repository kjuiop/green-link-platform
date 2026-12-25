package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customer.dto.CustomerProfileCommand;
import com.greenlink.shopcore.domain.customer.model.CashReceiptType;
import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerSegment;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;

/**
 * 고객 등록·거래처 정보 수정(#1095, #1138). phone 은 등록 때만 쓴다. 값 검증은 도메인이 한다 — 여기는 형태만.
 */
@SuppressWarnings("java:S107")
public record CustomerProfileRequest(String phone, String name, ShopCustomerSegment segment, String companyName,
                                     String contactName, String bizNo, String email, PaymentTerms paymentTerms,
                                     String postalCode, String bizAddress, String bizAddressDetail, String bizType,
                                     String bizItem, CashReceiptType cashReceiptType, String cashReceiptNumber) {

    public CustomerProfileCommand toCommand() {
        return new CustomerProfileCommand(phone, name,
            new CustomerProfile(segment, companyName, contactName, bizNo, email, paymentTerms, postalCode, bizAddress,
                bizAddressDetail, bizType, bizItem, cashReceiptType, cashReceiptNumber));
    }
}

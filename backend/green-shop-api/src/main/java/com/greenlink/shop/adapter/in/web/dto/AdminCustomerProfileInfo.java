package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.customer.model.CustomerProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.time.LocalDateTime;

/** 고객 거래처 정보(#1095). paymentTerms 는 enum 이름(없으면 null) */
public record AdminCustomerProfileInfo(String segment, String companyName, String contactName, String bizNo,
                                       String email, String paymentTerms, String updatedByName,
                                       LocalDateTime updatedAt) {

    static AdminCustomerProfileInfo from(ShopCustomer c) {
        CustomerProfile p = c.getProfile();
        return new AdminCustomerProfileInfo(p.segment().name(), p.companyName(), p.contactName(), p.bizNo(),
            p.email(), p.paymentTerms() == null ? null : p.paymentTerms().name(), c.getProfileUpdatedByName(),
            c.getProfileUpdatedAt());
    }
}

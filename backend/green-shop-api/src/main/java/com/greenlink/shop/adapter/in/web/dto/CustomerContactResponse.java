package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.customer.model.CustomerContact;

import java.time.LocalDateTime;

/** 고객 연락처(#1142). phone 은 숫자만 */
public record CustomerContactResponse(Long id, String name, String phone, String memo, LocalDateTime updatedAt) {

    public static CustomerContactResponse from(CustomerContact c) {
        return new CustomerContactResponse(c.getId(), c.getName(), c.getPhone(), c.getMemo(), c.getUpdatedAt());
    }
}

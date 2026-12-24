package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customer.dto.CustomerDuplicates;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;

import java.util.List;

/** 등록 전 중복 찾기(#1095). samePhone 이 있으면 등록할 수 없다 — sameBizNo 는 경고만 */
public record CustomerDuplicatesResponse(Item samePhone, List<Item> sameBizNo) {

    public record Item(Long id, String name, String phone, String segment, String companyName, String bizNo) {
        static Item from(ShopCustomer c) {
            return new Item(c.getId(), c.getName(), c.getPhone(), c.getProfile().segment().name(),
                c.getProfile().companyName(), c.getProfile().bizNo());
        }
    }

    public static CustomerDuplicatesResponse from(CustomerDuplicates d) {
        return new CustomerDuplicatesResponse(d.samePhone() == null ? null : Item.from(d.samePhone()),
            d.sameBizNo().stream().map(Item::from).toList());
    }
}

package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.customer.dto.CustomerContactCommand;
import jakarta.validation.constraints.Size;

/** 연락처 추가·수정(#1142). 값 검증은 도메인이 한다 — 여기선 지나치게 큰 요청만 막는다 */
public record CustomerContactRequest(@Size(max = 200) String name, @Size(max = 40) String phone,
                                     @Size(max = 400) String memo) {

    public CustomerContactCommand toCommand() {
        return new CustomerContactCommand(name, phone, memo);
    }
}

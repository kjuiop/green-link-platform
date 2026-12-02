package com.greenlink.shop.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrderLookupRequest(@NotBlank @Size(max = 30) String orderNo, @NotBlank @Size(max = 20) String phone) {

    @Override
    public String toString() {
        return "OrderLookupRequest[orderNo=" + orderNo + "]";
    }
}

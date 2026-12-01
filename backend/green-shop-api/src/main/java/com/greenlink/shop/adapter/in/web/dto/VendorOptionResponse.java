package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.salesetting.dto.VendorOption;

public record VendorOptionResponse(Long companyId, String name) {

    public static VendorOptionResponse from(VendorOption v) {
        return new VendorOptionResponse(v.companyId(), v.name());
    }
}

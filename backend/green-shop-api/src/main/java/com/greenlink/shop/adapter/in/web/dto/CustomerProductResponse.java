package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

/** 고객 공개용. 온우림 가격·메모·내부 상태는 포함하지 않는다. */
public record CustomerProductResponse(Long id, String source, String name, long salePrice, String category,
                                      Long vendorCompanyId, String vendorName) {

    public static CustomerProductResponse from(BrandSaleSetting s) {
        return new CustomerProductResponse(s.getId(), "ONURIM", s.getName(), s.getSalePrice(), s.getCategory(),
            s.getVendorCompanyId(), s.getVendorName());
    }
}

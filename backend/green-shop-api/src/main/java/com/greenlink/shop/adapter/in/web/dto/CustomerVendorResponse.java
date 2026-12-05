package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.vendor.dto.CustomerVendor;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

import java.util.List;

/** 고객 공개용. 온우림 가격·메모·전화번호는 넣지 않는다. 상품 id 는 주문 API 의 productId. */
public record CustomerVendorResponse(Long id, String name, long minPrice, List<Product> products) {

    public record Product(Long id, String name, String category, long salePrice) {
        static Product from(BrandSaleSetting s) {
            return new Product(s.getId(), s.getName(), s.getCategory(), s.getSalePrice());
        }
    }

    public static CustomerVendorResponse from(CustomerVendor v) {
        return new CustomerVendorResponse(v.companyId(), v.name(), v.minPrice(),
            v.products().stream().map(Product::from).toList());
    }
}

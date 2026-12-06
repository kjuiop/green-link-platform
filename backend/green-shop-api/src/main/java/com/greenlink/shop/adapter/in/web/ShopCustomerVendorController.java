package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.CustomerRegionResponse;
import com.greenlink.shop.adapter.in.web.dto.CustomerVendorResponse;
import com.greenlink.shopcore.application.vendor.usecase.CustomerVendorQueryUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** wreath 지역 선택·꽃집 추천용 공개 API. */
@RestController
public class ShopCustomerVendorController {

    private final CustomerVendorQueryUseCase queryUseCase;

    public ShopCustomerVendorController(CustomerVendorQueryUseCase queryUseCase) {
        this.queryUseCase = queryUseCase;
    }

    @GetMapping("/api/shop/brands/{slug}/regions")
    public List<CustomerRegionResponse> regions(@PathVariable String slug) {
        return queryUseCase.regions(slug).stream().map(CustomerRegionResponse::from).toList();
    }

    @GetMapping("/api/shop/brands/{slug}/vendors")
    public List<CustomerVendorResponse> vendors(@PathVariable String slug,
                                                @RequestParam(required = false) String sido,
                                                @RequestParam(required = false) String sigungu) {
        return queryUseCase.vendors(slug, sido, sigungu).stream().map(CustomerVendorResponse::from).toList();
    }
}

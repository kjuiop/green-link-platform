package com.greenlink.shop.adapter.in.web;

import com.greenlink.shop.adapter.in.web.dto.CustomerProductResponse;
import com.greenlink.shopcore.application.salesetting.usecase.BrandSaleSettingQueryUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ShopCustomerProductController {

    private final BrandSaleSettingQueryUseCase queryUseCase;

    public ShopCustomerProductController(BrandSaleSettingQueryUseCase queryUseCase) {
        this.queryUseCase = queryUseCase;
    }

    @GetMapping("/api/shop/brands/{slug}/products")
    public List<CustomerProductResponse> products(@PathVariable String slug) {
        return queryUseCase.listForCustomer(slug).stream().map(CustomerProductResponse::from).toList();
    }
}

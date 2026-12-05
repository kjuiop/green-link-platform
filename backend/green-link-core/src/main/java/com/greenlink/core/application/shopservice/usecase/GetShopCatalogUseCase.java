package com.greenlink.core.application.shopservice.usecase;

import com.greenlink.core.application.shopservice.dto.ShopProductResult;
import com.greenlink.core.application.shopservice.dto.ShopVendorResult;

import java.util.List;

public interface GetShopCatalogUseCase {
    List<ShopVendorResult> getVendors(String sido, String sigungu);

    List<ShopProductResult> getProducts(Long vendorCompanyId);
}

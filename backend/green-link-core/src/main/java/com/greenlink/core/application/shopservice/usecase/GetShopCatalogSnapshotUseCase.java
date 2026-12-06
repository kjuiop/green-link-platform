package com.greenlink.core.application.shopservice.usecase;

import com.greenlink.core.application.shopservice.dto.ShopCatalogProductPage;
import com.greenlink.core.application.shopservice.dto.ShopCatalogVendorResult;

import java.util.List;

public interface GetShopCatalogSnapshotUseCase {
    List<ShopCatalogVendorResult> getVendors();
    ShopCatalogProductPage getProducts(long afterId, int size);
}

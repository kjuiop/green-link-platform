package com.greenlink.shopcore.application.salesetting.dto;

import java.util.List;

public record CatalogSnapshot(List<Vendor> vendors, List<Product> products) {

    public record Vendor(Long companyId, String name, boolean available) {}

    public record Product(Long productId, Long vendorCompanyId, String name, long price, boolean enabled,
                          boolean deleted, boolean vendorAvailable, String category, int sortOrder, String memo) {}
}

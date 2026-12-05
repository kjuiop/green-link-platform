package com.greenlink.shopcore.application.salesetting.dto;

import java.util.List;

public record CatalogSnapshot(List<Vendor> vendors, List<Product> products) {

    /** regions 는 온우림 표기 그대로(정규화는 저장 시 RegionNames 로). */
    public record Vendor(Long companyId, String name, boolean available, List<Region> regions) {
        public Vendor {
            regions = regions == null ? List.of() : List.copyOf(regions);
        }

        public Vendor(Long companyId, String name, boolean available) {
            this(companyId, name, available, List.of());
        }
    }

    public record Region(String sido, String sigungu) {}

    public record Product(Long productId, Long vendorCompanyId, String name, long price, boolean enabled,
                          boolean deleted, boolean vendorAvailable, String category, int sortOrder, String memo) {}
}

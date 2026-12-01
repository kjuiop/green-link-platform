package com.greenlink.core.application.shopservice.dto;

import java.util.List;

public record ShopVendorResult(
        Long companyId,
        String companyName,
        List<Region> regions,
        long productCount,
        long minPrice
) {
    public record Region(String sido, String sigungu) {}
}

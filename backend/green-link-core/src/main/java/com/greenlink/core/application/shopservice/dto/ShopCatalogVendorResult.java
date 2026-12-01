package com.greenlink.core.application.shopservice.dto;

import java.util.List;

public record ShopCatalogVendorResult(Long companyId, String companyName, boolean available, List<Region> regions) {
    public record Region(String sido, String sigungu) {}
}

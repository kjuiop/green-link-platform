package com.greenlink.shopcore.application.salesetting.dto;

import java.util.List;

public record BulkMarginPreview(List<Item> items, int targetCount, int skippedCount) {

    public record Item(Long id, String name, long onurimPrice, Long currentSalePrice, long newSalePrice) {}
}

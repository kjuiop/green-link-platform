package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.salesetting.dto.BulkMarginPreview;

import java.util.List;

public record BulkMarginPreviewResponse(List<BulkMarginPreview.Item> items, int targetCount, int skippedCount) {

    public static BulkMarginPreviewResponse from(BulkMarginPreview p) {
        return new BulkMarginPreviewResponse(p.items(), p.targetCount(), p.skippedCount());
    }
}

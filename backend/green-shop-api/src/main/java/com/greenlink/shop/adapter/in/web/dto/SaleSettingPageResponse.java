package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.salesetting.dto.SaleSettingPage;

import java.util.List;

public record SaleSettingPageResponse(List<SaleSettingResponse> items, long total, int page, int size) {

    public static SaleSettingPageResponse from(SaleSettingPage p) {
        return new SaleSettingPageResponse(p.items().stream().map(SaleSettingResponse::from).toList(),
            p.total(), p.page(), p.size());
    }
}

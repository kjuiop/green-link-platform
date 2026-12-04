package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.vendor.dto.RegionGroup;

import java.util.List;

/** whole: 시도 어디든 배송하는 꽃집이 있다. */
public record CustomerRegionResponse(String sido, boolean whole, List<String> sigunguList) {

    public static CustomerRegionResponse from(RegionGroup g) {
        return new CustomerRegionResponse(g.sido(), g.whole(), g.sigunguList());
    }
}

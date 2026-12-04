package com.greenlink.shopcore.application.vendor.usecase;

import com.greenlink.shopcore.application.vendor.dto.CustomerVendor;
import com.greenlink.shopcore.application.vendor.dto.RegionGroup;

import java.util.List;

public interface CustomerVendorQueryUseCase {
    /** 고객 노출 상품이 있는 꽃집들이 배송하는 지역. 시도·시군구 가나다순. */
    List<RegionGroup> regions(String slug);

    /** 그 지역을 배송하는 꽃집(최저가 → 이름 순). sido 는 정식 명칭도 받는다. sigungu 가 비면 시도 전체. */
    List<CustomerVendor> vendors(String slug, String sido, String sigungu);
}

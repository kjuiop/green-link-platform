package com.greenlink.shopcore.domain.vendorregion.model;

/** 꽃집(온우림 수주사) 배송 지역. sido 는 약칭(서울·경기), sigungu 가 "전체"면 시도 전부. */
public record VendorRegion(Long vendorCompanyId, String sido, String sigungu) {

    public boolean isWholeSido() {
        return RegionNames.ALL_SIGUNGU.equals(sigungu);
    }
}

package com.greenlink.shopcore.domain.vendorregion.port;

import com.greenlink.shopcore.domain.vendorregion.model.VendorRegion;

import java.util.Collection;
import java.util.List;

/** 꽃집 배송 지역. 브랜드와 무관한 온우림 데이터라 동기화 때 통째로 바꾼다. */
public interface VendorRegionRepository {
    void replaceAll(List<VendorRegion> regions);
    List<VendorRegion> findByVendorCompanyIdIn(Collection<Long> vendorCompanyIds);
}

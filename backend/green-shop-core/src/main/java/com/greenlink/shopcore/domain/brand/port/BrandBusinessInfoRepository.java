package com.greenlink.shopcore.domain.brand.port;

import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;

import java.util.Optional;

public interface BrandBusinessInfoRepository {

    Optional<BrandBusinessInfo> findByBrandId(Long brandId);

    BrandBusinessInfo save(BrandBusinessInfo info);
}

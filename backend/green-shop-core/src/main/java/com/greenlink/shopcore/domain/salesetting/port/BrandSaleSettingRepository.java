package com.greenlink.shopcore.domain.salesetting.port;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 모든 조회는 brandId를 필수로 받는다(브랜드 간 격리). */
public interface BrandSaleSettingRepository {
    List<BrandSaleSetting> findAllByBrandId(Long brandId);
    Optional<BrandSaleSetting> findByIdAndBrandId(Long id, Long brandId);
    List<BrandSaleSetting> findAllByIdInAndBrandId(Collection<Long> ids, Long brandId);
    List<BrandSaleSetting> findExposedByBrandId(Long brandId);
    BrandSaleSetting save(BrandSaleSetting setting);
    List<BrandSaleSetting> saveAll(Collection<BrandSaleSetting> settings);
}

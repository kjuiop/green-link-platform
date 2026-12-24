package com.greenlink.shop.adapter.out.persistence.brand;

import com.greenlink.shopcore.domain.brand.model.BrandBusinessInfo;
import com.greenlink.shopcore.domain.brand.port.BrandBusinessInfoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
class ShopBrandBusinessInfoPersistenceAdapter implements BrandBusinessInfoRepository {

    private final ShopBrandBusinessInfoJpaRepository jpaRepository;

    ShopBrandBusinessInfoPersistenceAdapter(ShopBrandBusinessInfoJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<BrandBusinessInfo> findByBrandId(Long brandId) {
        return jpaRepository.findByBrandId(brandId).map(ShopBrandBusinessInfoJpaEntity::toDomain);
    }

    /** 브랜드당 1행 — 있으면 고치고 없으면 만든다 */
    @Override
    public BrandBusinessInfo save(BrandBusinessInfo info) {
        ShopBrandBusinessInfoJpaEntity e = jpaRepository.findByBrandId(info.brandId())
            .orElseGet(() -> ShopBrandBusinessInfoJpaEntity.of(info.brandId()));
        e.apply(info);
        return jpaRepository.saveAndFlush(e).toDomain();
    }
}

package com.greenlink.shop.adapter.out.persistence.salesetting;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.domain.salesetting.port.BrandSaleSettingRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
class ShopBrandSaleSettingPersistenceAdapter implements BrandSaleSettingRepository {

    private final ShopBrandSaleSettingJpaRepository jpaRepository;

    ShopBrandSaleSettingPersistenceAdapter(ShopBrandSaleSettingJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<BrandSaleSetting> findAllByBrandId(Long brandId) {
        return toDomain(jpaRepository.findByBrandId(brandId));
    }

    @Override
    public Optional<BrandSaleSetting> findByIdAndBrandId(Long id, Long brandId) {
        return jpaRepository.findByIdAndBrandId(id, brandId).map(ShopBrandSaleSettingJpaEntity::toDomain);
    }

    @Override
    public List<BrandSaleSetting> findAllByIdInAndBrandId(Collection<Long> ids, Long brandId) {
        return toDomain(jpaRepository.findByIdInAndBrandId(ids, brandId));
    }

    @Override
    public List<BrandSaleSetting> findExposedByBrandId(Long brandId) {
        return toDomain(jpaRepository.findByBrandIdAndDisplayYnTrueAndSellableTrueAndSalePriceIsNotNull(brandId));
    }

    @Override
    public BrandSaleSetting save(BrandSaleSetting setting) {
        return jpaRepository.save(ShopBrandSaleSettingJpaEntity.from(setting)).toDomain();
    }

    @Override
    public List<BrandSaleSetting> saveAll(Collection<BrandSaleSetting> settings) {
        return toDomain(jpaRepository.saveAll(settings.stream().map(ShopBrandSaleSettingJpaEntity::from).toList()));
    }

    private static List<BrandSaleSetting> toDomain(List<ShopBrandSaleSettingJpaEntity> entities) {
        return entities.stream().map(ShopBrandSaleSettingJpaEntity::toDomain).toList();
    }
}

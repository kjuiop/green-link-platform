package com.greenlink.shop.adapter.out.persistence.salesetting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface ShopBrandSaleSettingJpaRepository extends JpaRepository<ShopBrandSaleSettingJpaEntity, Long> {
    List<ShopBrandSaleSettingJpaEntity> findByBrandId(Long brandId);
    Optional<ShopBrandSaleSettingJpaEntity> findByIdAndBrandId(Long id, Long brandId);
    List<ShopBrandSaleSettingJpaEntity> findByIdInAndBrandId(Collection<Long> ids, Long brandId);
    List<ShopBrandSaleSettingJpaEntity> findByBrandIdAndDisplayYnTrueAndSellableTrueAndSalePriceIsNotNull(Long brandId);
}

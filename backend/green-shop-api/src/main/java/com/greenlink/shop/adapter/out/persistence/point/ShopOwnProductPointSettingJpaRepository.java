package com.greenlink.shop.adapter.out.persistence.point;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** #1207 */
interface ShopOwnProductPointSettingJpaRepository extends JpaRepository<ShopOwnProductPointSettingJpaEntity, Long> {
    Optional<ShopOwnProductPointSettingJpaEntity> findByBrandIdAndProductId(Long brandId, Long productId);

    List<ShopOwnProductPointSettingJpaEntity> findAllByBrandIdAndProductIdIn(Long brandId, Collection<Long> productIds);
}

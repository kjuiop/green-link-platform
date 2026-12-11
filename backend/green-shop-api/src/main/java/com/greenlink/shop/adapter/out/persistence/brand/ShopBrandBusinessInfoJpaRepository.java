package com.greenlink.shop.adapter.out.persistence.brand;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

interface ShopBrandBusinessInfoJpaRepository extends JpaRepository<ShopBrandBusinessInfoJpaEntity, Long> {

    Optional<ShopBrandBusinessInfoJpaEntity> findByBrandId(Long brandId);
}

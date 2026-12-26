package com.greenlink.shop.adapter.out.persistence.evidence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface ShopOrderEvidenceJpaRepository extends JpaRepository<ShopOrderEvidenceJpaEntity, Long> {

    Optional<ShopOrderEvidenceJpaEntity> findByBrandIdAndOrderId(Long brandId, Long orderId);

    List<ShopOrderEvidenceJpaEntity> findAllByBrandIdAndOrderIdIn(Long brandId, Collection<Long> orderIds);
}

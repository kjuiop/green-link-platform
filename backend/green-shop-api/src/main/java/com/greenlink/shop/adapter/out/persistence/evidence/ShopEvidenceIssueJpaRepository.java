package com.greenlink.shop.adapter.out.persistence.evidence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface ShopEvidenceIssueJpaRepository extends JpaRepository<ShopEvidenceIssueJpaEntity, Long> {

    List<ShopEvidenceIssueJpaEntity> findAllByBrandIdAndOrderIdOrderByIdDesc(Long brandId, Long orderId);
}

package com.greenlink.admin.adapter.out.persistence.shopservice;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopOrderLinkJpaRepository extends JpaRepository<ShopOrderLinkJpaEntity, Long> {
    Optional<ShopOrderLinkJpaEntity> findByExternalRef(String externalRef);
}

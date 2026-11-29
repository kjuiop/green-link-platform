package com.greenlink.shop.adapter.out.persistence.menu;

import org.springframework.data.jpa.repository.JpaRepository;

interface ShopMenuJpaRepository extends JpaRepository<ShopMenuJpaEntity, Long> {

    boolean existsByParentId(Long parentId);
}

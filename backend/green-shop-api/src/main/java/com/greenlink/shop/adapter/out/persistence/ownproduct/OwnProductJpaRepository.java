package com.greenlink.shop.adapter.out.persistence.ownproduct;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface OwnProductJpaRepository extends JpaRepository<OwnProductJpaEntity, Long>,
    JpaSpecificationExecutor<OwnProductJpaEntity> {
    Optional<OwnProductJpaEntity> findByIdAndBrandId(Long id, Long brandId);
    List<OwnProductJpaEntity> findAllByIdInAndBrandId(Collection<Long> ids, Long brandId);
    boolean existsByBrandIdAndCode(Long brandId, String code);
}

package com.greenlink.shop.adapter.out.persistence.statement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

interface ShopStatementLineJpaRepository extends JpaRepository<ShopStatementLineJpaEntity, Long> {

    List<ShopStatementLineJpaEntity> findAllByStatementIdInOrderByIdAsc(Collection<Long> statementIds);

    List<ShopStatementLineJpaEntity> findAllByBrandIdAndActiveOrderIdIn(Long brandId, Collection<Long> orderIds);
}

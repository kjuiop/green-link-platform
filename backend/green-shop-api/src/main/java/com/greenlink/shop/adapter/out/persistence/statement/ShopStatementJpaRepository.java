package com.greenlink.shop.adapter.out.persistence.statement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface ShopStatementJpaRepository extends JpaRepository<ShopStatementJpaEntity, Long> {

    Optional<ShopStatementJpaEntity> findByIdAndBrandId(Long id, Long brandId);

    List<ShopStatementJpaEntity> findAllByBrandIdAndCustomerIdAndMonthOrderByIdDesc(Long brandId, Long customerId,
                                                                                    String month);

    long countByBrandIdAndMonth(Long brandId, String month);
}

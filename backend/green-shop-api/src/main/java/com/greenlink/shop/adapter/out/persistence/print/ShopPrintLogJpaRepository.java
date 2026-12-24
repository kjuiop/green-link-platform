package com.greenlink.shop.adapter.out.persistence.print;

import com.greenlink.shopcore.domain.print.model.PrintDocType;
import com.greenlink.shopcore.domain.print.model.PrintStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface ShopPrintLogJpaRepository extends JpaRepository<ShopPrintLogJpaEntity, Long> {

    Optional<ShopPrintLogJpaEntity> findByIdAndBrandId(Long id, Long brandId);

    List<ShopPrintLogJpaEntity> findAllByBrandIdAndOrderIdOrderByIdDesc(Long brandId, Long orderId);

    boolean existsByBrandIdAndOrderIdAndDocTypeAndStatus(Long brandId, Long orderId, PrintDocType docType,
                                                        PrintStatus status);
}

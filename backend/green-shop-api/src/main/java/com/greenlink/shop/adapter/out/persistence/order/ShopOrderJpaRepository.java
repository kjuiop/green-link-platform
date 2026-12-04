package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

interface ShopOrderJpaRepository extends JpaRepository<ShopOrderJpaEntity, Long>, JpaSpecificationExecutor<ShopOrderJpaEntity> {
    Optional<ShopOrderJpaEntity> findByIdAndBrandId(Long id, Long brandId);
    Optional<ShopOrderJpaEntity> findByBrandIdAndOrderNo(Long brandId, String orderNo);
    boolean existsByBrandIdAndOrderNo(Long brandId, String orderNo);
    List<ShopOrderJpaEntity> findTop500ByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAsc(ShopOrderStatus status, LocalDateTime now);
    List<ShopOrderJpaEntity> findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(ShopOrderStatus status,
                                                                                            LocalDateTime now,
                                                                                            org.springframework.data.domain.Pageable page);
}

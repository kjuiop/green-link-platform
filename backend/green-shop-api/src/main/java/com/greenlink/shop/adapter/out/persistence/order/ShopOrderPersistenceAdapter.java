package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
class ShopOrderPersistenceAdapter implements ShopOrderRepository {

    private final ShopOrderJpaRepository jpaRepository;

    ShopOrderPersistenceAdapter(ShopOrderJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public ShopOrder save(ShopOrder order) {
        ShopOrderJpaEntity entity;
        if (order.getId() == null) {
            entity = ShopOrderJpaEntity.from(order);
        } else {
            entity = jpaRepository.findById(order.getId()).orElseThrow();
            entity.apply(order);
        }
        return jpaRepository.save(entity).toDomain();
    }

    @Override
    public Optional<ShopOrder> findByBrandIdAndOrderNo(Long brandId, String orderNo) {
        return jpaRepository.findByBrandIdAndOrderNo(brandId, orderNo).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public boolean existsByBrandIdAndOrderNo(Long brandId, String orderNo) {
        return jpaRepository.existsByBrandIdAndOrderNo(brandId, orderNo);
    }

    @Override
    public List<ShopOrder> findPendingExpired(LocalDateTime now) {
        return jpaRepository
            .findTop500ByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAsc(ShopOrderStatus.PAYMENT_PENDING, now)
            .stream().map(ShopOrderJpaEntity::toDomain).toList();
    }
}

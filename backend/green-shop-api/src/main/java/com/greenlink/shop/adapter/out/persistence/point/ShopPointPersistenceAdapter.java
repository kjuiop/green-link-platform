package com.greenlink.shop.adapter.out.persistence.point;

import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.model.PointTransactionType;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.OptionalLong;

@Repository
class ShopPointPersistenceAdapter implements ShopPointRepository {

    private final ShopPointTransactionJpaRepository jpaRepository;

    ShopPointPersistenceAdapter(ShopPointTransactionJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public long balanceOf(Long customerId) {
        Long balance = jpaRepository.balanceOf(customerId);
        return balance == null ? 0 : balance;
    }

    @Override
    public long increase(Long customerId, long amount) {
        if (jpaRepository.increase(customerId, amount) == 0) {
            throw new IllegalStateException("포인트 잔액을 바꿀 고객이 없습니다 customerId=" + customerId);
        }
        return balanceOf(customerId);
    }

    @Override
    public OptionalLong decrease(Long customerId, long amount) {
        return jpaRepository.decrease(customerId, amount) == 0 ? OptionalLong.empty()
            : OptionalLong.of(balanceOf(customerId));
    }

    @Override
    public PointTransaction append(PointTransaction transaction) {
        return jpaRepository.saveAndFlush(ShopPointTransactionJpaEntity.from(transaction)).toDomain();
    }

    @Override
    public boolean existsEarn(Long orderId) {
        return orderId != null && jpaRepository.existsByOrderIdAndType(orderId, PointTransactionType.EARN);
    }

    @Override
    public boolean existsDedupKey(String dedupKey) {
        return jpaRepository.existsByDedupKey(dedupKey);
    }

    @Override
    public List<PointTransaction> findRecent(Long brandId, Long customerId, LocalDateTime since, int limit) {
        return jpaRepository.findRecent(brandId, customerId, since, PageRequest.of(0, limit)).stream()
            .map(ShopPointTransactionJpaEntity::toDomain).toList();
    }

    @Override
    public void moveTransactions(Long brandId, Long fromCustomerId, Long toCustomerId) {
        jpaRepository.moveTransactions(brandId, fromCustomerId, toCustomerId);
    }

    @Override
    public List<OrderNet> orderNetsForUpdate(Long orderId) {
        return jpaRepository.orderNetsForUpdate(orderId).stream()
            .map(r -> new OrderNet(((Number) r[0]).longValue(), ((Number) r[1]).longValue(), ((Number) r[2]).intValue()))
            .toList();
    }

    @Override
    public java.util.Map<Long, Long> orderNets(java.util.Collection<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return java.util.Map.of();
        }
        java.util.Map<Long, Long> out = new java.util.HashMap<>();
        jpaRepository.orderNets(orderIds).forEach(r -> out.put((Long) r[0], ((Number) r[1]).longValue()));
        return out;
    }

    @Override
    public List<TypeTotal> totalsByType(Long brandId, Long customerId) {
        return jpaRepository.totalsByType(brandId, customerId).stream()
            .map(r -> new TypeTotal(PointTransactionType.valueOf((String) r[0]), ((Number) r[1]).intValue() == 1,
                ((Number) r[2]).longValue()))
            .toList();
    }

    @Override
    public java.util.Map<Long, Long> balancesOf(java.util.Collection<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return java.util.Map.of();
        }
        java.util.Map<Long, Long> out = new java.util.HashMap<>();
        jpaRepository.balancesOf(customerIds)
            .forEach(r -> out.put(((Number) r[0]).longValue(), ((Number) r[1]).longValue()));
        return out;
    }

    @Override
    public long add(Long customerId, long delta) {
        return increase(customerId, delta);
    }
}

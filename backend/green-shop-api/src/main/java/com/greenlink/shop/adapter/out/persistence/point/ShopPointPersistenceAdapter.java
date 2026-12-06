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
    public List<PointTransaction> findRecent(Long brandId, Long customerId, LocalDateTime since, int limit) {
        return jpaRepository.findRecent(brandId, customerId, since, PageRequest.of(0, limit)).stream()
            .map(ShopPointTransactionJpaEntity::toDomain).toList();
    }

    @Override
    public void moveTransactions(Long brandId, Long fromCustomerId, Long toCustomerId) {
        jpaRepository.moveTransactions(brandId, fromCustomerId, toCustomerId);
    }
}

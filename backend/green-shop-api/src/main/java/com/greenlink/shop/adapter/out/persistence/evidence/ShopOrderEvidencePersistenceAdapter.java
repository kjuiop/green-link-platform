package com.greenlink.shop.adapter.out.persistence.evidence;

import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;
import com.greenlink.shopcore.domain.evidence.port.OrderEvidenceRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
class ShopOrderEvidencePersistenceAdapter implements OrderEvidenceRepository {

    private final ShopOrderEvidenceJpaRepository jpaRepository;

    ShopOrderEvidencePersistenceAdapter(ShopOrderEvidenceJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<OrderEvidence> findByOrderId(Long brandId, Long orderId) {
        return jpaRepository.findByBrandIdAndOrderId(brandId, orderId).map(ShopOrderEvidenceJpaEntity::toDomain);
    }

    @Override
    public Map<Long, EvidenceStatus> statusesOf(Long brandId, Collection<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Map.of();
        }
        return jpaRepository.findAllByBrandIdAndOrderIdIn(brandId, orderIds).stream()
            .collect(Collectors.toMap(ShopOrderEvidenceJpaEntity::getOrderId, ShopOrderEvidenceJpaEntity::getStatus,
                (a, b) -> a));
    }

    @Override
    public OrderEvidence save(OrderEvidence evidence) {
        ShopOrderEvidenceJpaEntity e;
        if (evidence.getId() == null) {
            e = ShopOrderEvidenceJpaEntity.from(evidence);
        } else {
            e = jpaRepository.findById(evidence.getId()).orElseThrow();
            // 읽은 뒤 다른 사람이 먼저 바꿨으면 거절(낙관적 잠금 — 영속 엔티티의 버전은 덮어쓸 수 없어 직접 비교)
            if (!Objects.equals(e.getVersion(), evidence.getVersion())) {
                throw new ObjectOptimisticLockingFailureException(ShopOrderEvidenceJpaEntity.class, evidence.getId());
            }
            e.apply(evidence);
        }
        return jpaRepository.saveAndFlush(e).toDomain();
    }
}

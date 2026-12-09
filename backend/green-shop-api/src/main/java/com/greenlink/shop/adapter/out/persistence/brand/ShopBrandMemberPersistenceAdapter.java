package com.greenlink.shop.adapter.out.persistence.brand;

import com.greenlink.shopcore.domain.brand.model.ShopBrandMember;
import com.greenlink.shopcore.domain.brand.port.ShopBrandMemberRepository;
import org.springframework.stereotype.Repository;

import com.greenlink.shopcore.application.access.dto.ShopAdminChangedEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
/** 저장할 때마다 관리자 상태 캐시를 비우도록 알린다(#1066) — 어떤 서비스가 바꿔도 놓치지 않게 저장소에서 */
class ShopBrandMemberPersistenceAdapter implements ShopBrandMemberRepository {

    private final ShopBrandMemberJpaRepository jpaRepository;
    private final ApplicationEventPublisher events;

    ShopBrandMemberPersistenceAdapter(ShopBrandMemberJpaRepository jpaRepository, ApplicationEventPublisher events) {
        this.jpaRepository = jpaRepository;
        this.events = events;
    }

    @Override
    public Set<Long> findBrandIdsByMemberId(Long memberId) {
        return jpaRepository.findByMemberIdAndDeletedAtIsNull(memberId).stream()
            .map(ShopBrandMemberJpaEntity::getBrandId)
            .collect(Collectors.toSet());
    }

    @Override
    public Map<Long, Set<Long>> findBrandIdsByMemberIds(Collection<Long> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return jpaRepository.findByMemberIdInAndDeletedAtIsNull(memberIds).stream()
            .collect(Collectors.groupingBy(ShopBrandMemberJpaEntity::getMemberId,
                Collectors.mapping(ShopBrandMemberJpaEntity::getBrandId, Collectors.toSet())));
    }

    @Override
    public boolean exists(Long brandId, Long memberId) {
        return jpaRepository.existsByBrandIdAndMemberIdAndDeletedAtIsNull(brandId, memberId);
    }

    @Override
    public ShopBrandMember save(ShopBrandMember member) {
        ShopBrandMember saved = jpaRepository.save(ShopBrandMemberJpaEntity.from(member)).toDomain();
        changed();
        return saved;
    }

    @Override
    public void replaceAssignments(Long memberId, Set<Long> brandIds, LocalDateTime now) {
        List<ShopBrandMemberJpaEntity> rows = jpaRepository.findByMemberId(memberId);
        Set<Long> existing = new HashSet<>();
        for (ShopBrandMemberJpaEntity row : rows) {
            existing.add(row.getBrandId());
            if (brandIds.contains(row.getBrandId())) {
                row.restore();
            } else {
                row.softDelete(now);
            }
        }
        for (Long brandId : brandIds) {
            if (!existing.contains(brandId)) {
                jpaRepository.save(ShopBrandMemberJpaEntity.from(ShopBrandMember.assign(brandId, memberId)));
            }
        }
        changed();
    }

    @Override
    public void unassignAllByMemberId(Long memberId, LocalDateTime now) {
        jpaRepository.softDeleteByMemberId(memberId, now);
        changed();
    }

    @Override
    public void unassignAllByBrandId(Long brandId, LocalDateTime now) {
        jpaRepository.softDeleteByBrandId(brandId, now);
        changed();
    }

    private void changed() {
        events.publishEvent(new ShopAdminChangedEvent());
    }
}

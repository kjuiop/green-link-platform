package com.greenlink.shop.adapter.out.persistence.member;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.member.model.ShopAdminMember;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import com.greenlink.shopcore.domain.member.port.ShopAdminMemberRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import com.greenlink.shopcore.application.access.dto.ShopAdminChangedEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

@Repository
/** 저장할 때마다 관리자 상태 캐시를 비우도록 알린다(#1066) — 어떤 서비스가 바꿔도 놓치지 않게 저장소에서 */
class ShopAdminMemberPersistenceAdapter implements ShopAdminMemberRepository {

    private final ShopAdminMemberJpaRepository jpaRepository;
    private final ApplicationEventPublisher events;

    ShopAdminMemberPersistenceAdapter(ShopAdminMemberJpaRepository jpaRepository, ApplicationEventPublisher events) {
        this.jpaRepository = jpaRepository;
        this.events = events;
    }

    @Override
    public Optional<ShopAdminMember> findById(Long id) {
        return jpaRepository.findById(id).map(ShopAdminMemberJpaEntity::toDomain);
    }

    @Override
    public List<ShopAdminMember> findAllByIds(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findAllById(ids).stream().map(ShopAdminMemberJpaEntity::toDomain).toList();
    }

    @Override
    public Optional<ShopAdminMember> findByAdminId(Long adminId) {
        return jpaRepository.findByAdminId(adminId).map(ShopAdminMemberJpaEntity::toDomain);
    }

    @Override
    public List<ShopAdminMember> findAll(ShopAdminStatus status) {
        List<ShopAdminMemberJpaEntity> rows = status == null
            ? jpaRepository.findByStatusNotOrderByRequestedAtDesc(ShopAdminStatus.REMOVED)
            : jpaRepository.findByStatusOrderByRequestedAtDesc(status);
        return rows.stream().map(ShopAdminMemberJpaEntity::toDomain).toList();
    }

    @Override
    public List<ShopAdminMember> findAllByCompanyId(Long companyId, ShopAdminStatus status) {
        List<ShopAdminMemberJpaEntity> rows = status == null
            ? jpaRepository.findByCompanyIdAndStatusNotOrderByRequestedAtDesc(companyId, ShopAdminStatus.REMOVED)
            : jpaRepository.findByCompanyIdAndStatusOrderByRequestedAtDesc(companyId, status);
        return rows.stream().map(ShopAdminMemberJpaEntity::toDomain).toList();
    }

    @Override
    public long countApprovedByCompanyIdAndRole(Long companyId, ShopRole role) {
        return jpaRepository.countByCompanyIdAndRoleAndStatus(companyId, role, ShopAdminStatus.APPROVED);
    }

    @Override
    public boolean existsApprovedByCompanyId(Long companyId) {
        return jpaRepository.existsByCompanyIdAndStatus(companyId, ShopAdminStatus.APPROVED);
    }

    @Override
    public ShopAdminMember save(ShopAdminMember member) {
        ShopAdminMemberJpaEntity entity = member.getId() == null
            ? ShopAdminMemberJpaEntity.from(member)
            : jpaRepository.findById(member.getId()).map(e -> { e.apply(member); return e; })
                .orElseGet(() -> ShopAdminMemberJpaEntity.from(member));
        try {
            ShopAdminMember saved = jpaRepository.save(entity).toDomain();
            changed();
            return saved;
        } catch (DataIntegrityViolationException e) {
            throw new ShopBusinessException(ShopErrorCode.ACCESS_ALREADY_REQUESTED);
        }
    }

    private void changed() {
        events.publishEvent(new ShopAdminChangedEvent());
    }
}

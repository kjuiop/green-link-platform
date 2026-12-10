package com.greenlink.shop.adapter.out.persistence.audit;

import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.model.AuditLogFilter;
import com.greenlink.shopcore.domain.audit.model.AuditLogPage;
import com.greenlink.shopcore.domain.audit.port.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ShopAuditLogPersistenceAdapter implements AuditLogRepository {

    private final ShopAuditLogJpaRepository jpaRepository;

    public ShopAuditLogPersistenceAdapter(ShopAuditLogJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public AuditLog save(AuditLog log) {
        return jpaRepository.save(ShopAuditLogJpaEntity.from(log)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogPage search(AuditLogFilter f, int page, int size) {
        Page<ShopAuditLogJpaEntity> result = jpaRepository.search(f.companyId(), f.from(), f.to(), f.action(),
            f.actorAdminId(), PageRequest.of(page, size));
        return new AuditLogPage(result.map(ShopAuditLogJpaEntity::toDomain).getContent(), result.getTotalElements(),
            page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<AuditLog> findByTarget(Long brandId, String targetType, String targetId, int limit) {
        return jpaRepository.findByBrandIdAndTargetTypeAndTargetIdOrderByAtAscIdAsc(brandId, targetType, targetId,
            PageRequest.of(0, limit)).stream().map(ShopAuditLogJpaEntity::toDomain).toList();
    }
}

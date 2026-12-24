package com.greenlink.shopcore.application.audit.service;

import com.greenlink.shopcore.application.audit.dto.AuditActor;
import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.port.AuditActorProvider;
import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.port.AuditLogRepository;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 감사 로그 기록(#1068). 호출한 서비스의 트랜잭션에 함께 들어간다 — 변경이 롤백되면 기록도 남지 않고,
 * 기록이 실패하면 변경도 롤백된다. 외부 API 때문에 트랜잭션이 없는 서비스는 저장 직후 따로 기록한다.
 */
@Component
public class AuditRecorder {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AuditRecorder.class);

    private final AuditLogRepository repository;
    private final AuditActorProvider actorProvider;
    private final ShopBrandRepository brandRepository;
    private final Clock clock;

    public AuditRecorder(AuditLogRepository repository, AuditActorProvider actorProvider,
                         ShopBrandRepository brandRepository, Clock clock) {
        this.repository = repository;
        this.brandRepository = brandRepository;
        this.actorProvider = actorProvider;
        this.clock = clock;
    }

    @Transactional
    public void record(AuditEntry entry) {
        write(entry);
    }

    /**
     * 트랜잭션 없이(외부 API 때문에) 이미 저장이 끝난 뒤 남길 때 — 저장소 save 가 자체 트랜잭션.
     * 기록 실패로 이미 끝난 변경을 오류로 돌려주지 않도록 실패는 로그로만 남긴다.
     */
    public void recordAfterCommit(AuditEntry entry) {
        try {
            write(entry);
        } catch (RuntimeException e) {
            log.error("audit.record.failed action={} target={}:{}", entry.action(), entry.targetType(), entry.targetId(), e);
        }
    }

    private void write(AuditEntry entry) {
        AuditActor actor = actorProvider.current();
        Long companyId = companyOf(entry, actor);
        repository.save(new AuditLog(null, LocalDateTime.now(clock), actor.adminId(), actor.role(), companyId,
            entry.brandId(), entry.action(), entry.targetType(),
            entry.targetId() == null ? null : String.valueOf(entry.targetId()), entry.summary(), actor.ip()));
    }

    /** 대상 회사 → 브랜드의 회사 → 행위자 회사(슈퍼는 null) 순. */
    private Long companyOf(AuditEntry entry, AuditActor actor) {
        if (entry.companyId() != null) {
            return entry.companyId();
        }
        if (entry.brandId() != null) {
            Long brandCompany = brandRepository.findById(entry.brandId()).map(ShopBrand::getCompanyId).orElse(null);
            if (brandCompany != null) {
                return brandCompany;
            }
        }
        return actor.companyId();
    }
}

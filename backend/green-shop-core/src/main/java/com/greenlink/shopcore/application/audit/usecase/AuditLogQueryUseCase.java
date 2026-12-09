package com.greenlink.shopcore.application.audit.usecase;

import com.greenlink.shopcore.application.audit.dto.AuditLogViewPage;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.audit.model.AuditAction;

import java.time.LocalDate;

public interface AuditLogQueryUseCase {

    /** 슈퍼=전체(companyId 로 좁히기 선택), 파트너=자기 회사만. 그 외 거절. */
    AuditLogViewPage list(ManagementActor actor, Long companyId, LocalDate from, LocalDate to, AuditAction action,
                          Long actorAdminId, int page, int size);
}

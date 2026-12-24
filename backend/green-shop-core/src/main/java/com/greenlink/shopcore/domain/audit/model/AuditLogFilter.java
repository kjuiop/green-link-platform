package com.greenlink.shopcore.domain.audit.model;

import java.time.LocalDateTime;

/** companyId 가 null 이면 전체(슈퍼만). */
public record AuditLogFilter(Long companyId, LocalDateTime from, LocalDateTime to, AuditAction action, Long actorAdminId) {}

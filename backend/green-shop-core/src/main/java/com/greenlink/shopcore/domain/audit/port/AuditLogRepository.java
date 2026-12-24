package com.greenlink.shopcore.domain.audit.port;

import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.model.AuditLogFilter;
import com.greenlink.shopcore.domain.audit.model.AuditLogPage;

public interface AuditLogRepository {
    AuditLog save(AuditLog log);

    /** 최신순 */
    AuditLogPage search(AuditLogFilter filter, int page, int size);

    /** 한 대상의 기록, 시간순(오래된 것 먼저) 최대 limit 건(#1091 주문 이력) */
    java.util.List<AuditLog> findByTarget(Long brandId, String targetType, String targetId, int limit);
}

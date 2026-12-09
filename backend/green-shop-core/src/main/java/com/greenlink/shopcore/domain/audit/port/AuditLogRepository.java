package com.greenlink.shopcore.domain.audit.port;

import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.model.AuditLogFilter;
import com.greenlink.shopcore.domain.audit.model.AuditLogPage;

public interface AuditLogRepository {
    AuditLog save(AuditLog log);

    /** 최신순 */
    AuditLogPage search(AuditLogFilter filter, int page, int size);
}

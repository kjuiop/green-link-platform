package com.greenlink.shopcore.domain.audit.model;

import java.util.List;

public record AuditLogPage(List<AuditLog> items, long total, int page, int size) {}

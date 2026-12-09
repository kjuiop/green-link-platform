package com.greenlink.shopcore.application.audit.dto;

import java.util.List;

public record AuditLogViewPage(List<AuditLogView> items, long total, int page, int size) {}

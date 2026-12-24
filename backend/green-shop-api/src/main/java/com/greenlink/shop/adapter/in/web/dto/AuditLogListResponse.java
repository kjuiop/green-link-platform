package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.audit.dto.AuditLogViewPage;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.auth.ShopRole;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public record AuditLogListResponse(List<Item> items, long total, int page, int size, List<ActionOption> actions) {

    public record Item(Long id, LocalDateTime at, Long actorAdminId, String actorLoginId, String actorName,
                       ShopRole actorRole, Long companyId, Long brandId, AuditAction action, String actionLabel,
                       String targetType, String targetId, String targetLabel, String summary, String ip) {}

    public record ActionOption(AuditAction value, String label) {}

    public static AuditLogListResponse from(AuditLogViewPage page) {
        return new AuditLogListResponse(page.items().stream().map(v -> {
            AuditLog l = v.log();
            return new Item(l.id(), l.at(), l.actorAdminId(), v.actorLoginId(), v.actorName(), l.actorRole(),
                l.companyId(), l.brandId(), l.action(), l.action().label(), l.targetType(), l.targetId(),
                v.targetLabel(), l.summary(), l.ip());
        }).toList(), page.total(), page.page(), page.size(),
            Arrays.stream(AuditAction.values()).map(a -> new ActionOption(a, a.label())).toList());
    }
}

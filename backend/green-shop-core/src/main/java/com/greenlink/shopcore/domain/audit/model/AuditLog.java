package com.greenlink.shopcore.domain.audit.model;

import com.greenlink.shopcore.domain.auth.ShopRole;

import java.time.LocalDateTime;

/** 누가·언제·무엇을 바꿨나(#1068). 비밀값(키·비밀번호)은 summary 에 넣지 않는다. */
public record AuditLog(Long id, LocalDateTime at, Long actorAdminId, ShopRole actorRole, Long companyId, Long brandId,
                       AuditAction action, String targetType, String targetId, String summary, String ip) {

    public static final int SUMMARY_MAX = 500;

    public AuditLog {
        if (summary != null && summary.length() > SUMMARY_MAX) {
            summary = summary.substring(0, SUMMARY_MAX - 1) + "…";
        }
    }
}

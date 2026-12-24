package com.greenlink.shopcore.application.audit.dto;

import com.greenlink.shopcore.domain.auth.ShopRole;

/** 지금 요청한 관리자. 요청 밖(배치 등)이면 모두 null. */
public record AuditActor(Long adminId, ShopRole role, Long companyId, String ip) {
    public static final AuditActor NONE = new AuditActor(null, null, null, null);
}

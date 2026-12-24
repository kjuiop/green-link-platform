package com.greenlink.shopcore.application.audit.dto;

import com.greenlink.shopcore.domain.audit.model.AuditAction;

/**
 * 기록할 내용. companyId 는 대상의 회사(슈퍼가 바꿔도 그 회사 기록으로 남는다). 회사와 무관한 것(메뉴·사이트 설정)은 null.
 */
public record AuditEntry(AuditAction action, Long companyId, Long brandId, String targetType, Object targetId, String summary) {

    public static AuditEntry of(AuditAction action, Long companyId, Long brandId, String targetType, Object targetId,
                                String summary) {
        return new AuditEntry(action, companyId, brandId, targetType, targetId, summary);
    }
}

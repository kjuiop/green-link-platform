package com.greenlink.shopcore.application.audit.port;

import com.greenlink.shopcore.application.audit.dto.AuditActor;

/** 현재 요청의 관리자·IP (api 모듈이 SecurityContext 로 구현). */
public interface AuditActorProvider {
    AuditActor current();
}

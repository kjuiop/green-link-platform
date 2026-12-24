package com.greenlink.shopcore.application.audit.dto;

import com.greenlink.shopcore.domain.audit.model.AuditLog;

/** 화면용 — 행위자·대상 관리자의 아이디·이름은 온우림 계정에서 채운다(못 가져오면 null). */
public record AuditLogView(AuditLog log, String actorLoginId, String actorName, String targetLabel) {}

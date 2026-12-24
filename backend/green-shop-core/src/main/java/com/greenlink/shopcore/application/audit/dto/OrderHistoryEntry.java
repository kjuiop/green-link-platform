package com.greenlink.shopcore.application.audit.dto;

import com.greenlink.shopcore.domain.audit.model.AuditAction;

import java.time.LocalDateTime;

/** 주문 상세의 이력 한 줄(#1091). actorName 은 이름 조회에 실패하면 null */
public record OrderHistoryEntry(LocalDateTime at, AuditAction action, String actorName, String summary) {}

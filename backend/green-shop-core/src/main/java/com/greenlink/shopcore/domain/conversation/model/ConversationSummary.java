package com.greenlink.shopcore.domain.conversation.model;

import java.time.LocalDateTime;

/**
 * 대화 하나의 요약(관리자 목록). orderNo: 이 대화에서 접수한 주문(여럿이면 하나),
 * problemCount: 읽기 실패·AI 오류 줄 수, preview: 고객이 처음 보낸 문장(앞부분).
 */
public record ConversationSummary(String conversationId, LocalDateTime startedAt, LocalDateTime lastAt, long lineCount,
                                  String orderNo, long problemCount, String preview) {}

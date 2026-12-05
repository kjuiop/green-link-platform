package com.greenlink.shopcore.domain.conversation.model;

import java.time.LocalDateTime;

/**
 * wreath 고객 대화 한 줄. 고객 대응·규칙 개선용으로 기한 없이 보관한다(사용자 결정, 2026-12-04).
 * 휴대폰 번호는 원본 그대로 둔다(주문에도 원본이 저장됨). orderNo 는 wreath 주문 연동 때 대화와 주문을 잇기 위해 둔다.
 */
public record ConversationLog(Long id, Long brandId, String conversationId, String userKey, ConversationStage stage,
                              ConversationRole role, ConversationLogKind kind, String content, String detail,
                              String orderNo, LocalDateTime createdAt) {
}

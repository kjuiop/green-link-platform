package com.greenlink.shopcore.application.conversation.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage;

import java.util.List;

/**
 * 고객 관리 안의 상담 기록 — 그 고객 주문과 연결된 대화만 본다.
 * 브랜드 접근 규칙은 고객 관리와 같다(슈퍼 전체, 파트너 자기 회사, 브랜드 관리자 배정 브랜드).
 */
public interface ConversationLogQueryUseCase {
    ConversationSummaryPage listForCustomer(ManagementActor actor, Long brandId, Long customerId, int page, int size);

    /** 그 고객 주문과 연결된 대화가 아니면 CONVERSATION_NOT_FOUND */
    List<ConversationLog> getForCustomer(ManagementActor actor, Long brandId, Long customerId, String conversationId);
}

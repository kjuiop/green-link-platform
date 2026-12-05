package com.greenlink.shopcore.application.conversation.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage;

import java.util.List;

/** shop-admin 상담 기록. 슈퍼·파트너·브랜드 관리자 공용 — 브랜드 접근 규칙은 주문·고객 관리와 같다. */
public interface ConversationLogQueryUseCase {
    /** customerId 가 있으면 그 고객 주문과 연결된 대화만 */
    ConversationSummaryPage list(ManagementActor actor, Long brandId, String keyword, Long customerId,
                                 boolean problemsOnly, int page, int size);
    List<ConversationLog> get(ManagementActor actor, Long brandId, String conversationId);
}

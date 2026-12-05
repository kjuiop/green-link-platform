package com.greenlink.shopcore.domain.conversation.port;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;

import java.util.List;

public interface ConversationLogRepository {

    void saveAll(List<ConversationLog> logs);

    /** 브랜드 안 대화 요약, 마지막 줄 시각 최신순 */
    com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage searchConversations(
        Long brandId, com.greenlink.shopcore.domain.conversation.model.ConversationSearch search, int page, int size);

    /** 대화 한 건의 줄들, 오래된 순 최대 limit 줄 */
    List<ConversationLog> findConversation(Long brandId, String conversationId, int limit);
}

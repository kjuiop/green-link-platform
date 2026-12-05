package com.greenlink.shopcore.domain.conversation.port;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;

import java.util.List;

public interface ConversationLogRepository {

    void saveAll(List<ConversationLog> logs);

    /** 주문번호들과 연결된(주문 접수 줄이 있는) 대화 요약, 마지막 줄 시각 최신순 */
    com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage searchByOrderNos(
        Long brandId, List<String> orderNos, int page, int size);

    /** 대화에 주문번호들 중 하나의 주문 접수 줄이 있는가 */
    boolean containsOrder(Long brandId, String conversationId, List<String> orderNos);

    /** 대화 한 건의 줄들, 오래된 순 최대 limit 줄 */
    List<ConversationLog> findConversation(Long brandId, String conversationId, int limit);
}

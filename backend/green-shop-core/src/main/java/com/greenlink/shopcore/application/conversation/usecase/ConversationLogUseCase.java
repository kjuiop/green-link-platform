package com.greenlink.shopcore.application.conversation.usecase;

import com.greenlink.shopcore.application.conversation.dto.ConversationMessageCommand;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationStage;

import java.util.List;

/**
 * wreath 대화 기록. 기록 실패가 고객 화면을 막지 않도록 예외를 밖으로 던지지 않는다.
 * userKey(프록시를 거친 브라우저)가 없거나 대화 ID 가 UUID 가 아니면 저장하지 않는다.
 */
public interface ConversationLogUseCase {

    void recordMessages(String slug, String conversationId, String userKey, String clientKey,
                        List<ConversationMessageCommand> messages);

    /** 서버가 직접 남기는 AI 요청 기록. input: 고객 원문, detail: 응답(JSON) 또는 실패 코드. */
    void recordAi(String slug, String conversationId, String userKey, ConversationStage stage, ConversationLogKind kind,
                  String input, String detail);

    /** 주문 접수 한 줄(대화와 주문을 잇는다). order_no 컬럼에 주문번호를 남긴다. */
    void recordOrder(String slug, String conversationId, String userKey, String orderNo, long totalAmount);
}

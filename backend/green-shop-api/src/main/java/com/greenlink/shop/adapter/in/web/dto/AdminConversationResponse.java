package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;

import java.time.LocalDateTime;
import java.util.List;

/** 대화 한 건. userKey(접속 식별자)는 내리지 않는다. */
public record AdminConversationResponse(String conversationId, List<Line> lines) {

    public record Line(Long id, String stage, String role, String kind, String content, String detail, String orderNo,
                       LocalDateTime createdAt) {}

    public static AdminConversationResponse from(String conversationId, List<ConversationLog> logs) {
        return new AdminConversationResponse(conversationId, logs.stream()
            .map(l -> new Line(l.id(), l.stage().name(), l.role().name(), l.kind().name(), l.content(), l.detail(),
                l.orderNo(), l.createdAt()))
            .toList());
    }
}

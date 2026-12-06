package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.conversation.model.ConversationSummary;
import com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage;

import java.util.List;

public record AdminConversationListResponse(List<ConversationSummary> items, long total, int page, int size) {
    public static AdminConversationListResponse from(ConversationSummaryPage p) {
        return new AdminConversationListResponse(p.items(), p.total(), p.page(), p.size());
    }
}

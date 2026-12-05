package com.greenlink.shopcore.domain.conversation.model;

import java.util.List;

public record ConversationSummaryPage(List<ConversationSummary> items, long total, int page, int size) {
    public static ConversationSummaryPage empty(int page, int size) {
        return new ConversationSummaryPage(List.of(), 0, page, size);
    }
}

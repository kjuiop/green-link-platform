package com.greenlink.shopcore.domain.conversation.port;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;

import java.util.List;

public interface ConversationLogRepository {

    void saveAll(List<ConversationLog> logs);
}

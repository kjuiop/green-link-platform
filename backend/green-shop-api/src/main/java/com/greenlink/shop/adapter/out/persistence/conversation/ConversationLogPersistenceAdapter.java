package com.greenlink.shop.adapter.out.persistence.conversation;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.port.ConversationLogRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
class ConversationLogPersistenceAdapter implements ConversationLogRepository {

    private final ConversationLogJpaRepository jpaRepository;

    ConversationLogPersistenceAdapter(ConversationLogJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public void saveAll(List<ConversationLog> logs) {
        jpaRepository.saveAll(logs.stream().map(ConversationLogJpaEntity::from).toList());
    }
}

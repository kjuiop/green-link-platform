package com.greenlink.shop.adapter.out.persistence.conversation;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationRole;
import com.greenlink.shopcore.domain.conversation.model.ConversationStage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** wreath 대화 기록. 기한 없이 보관한다. */
@Entity
@Table(name = "shop_conversation_logs", indexes = {
    @Index(name = "idx_shop_conversation_logs_conversation", columnList = "conversation_id"),
    @Index(name = "idx_shop_conversation_logs_created", columnList = "created_at"),
    @Index(name = "idx_shop_conversation_logs_order", columnList = "order_no")})
public class ConversationLogJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "conversation_id", nullable = false, length = 36)
    private String conversationId;

    @Column(name = "user_key", length = 60)
    private String userKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ConversationStage stage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ConversationRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConversationLogKind kind;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(columnDefinition = "TEXT")
    private String detail;

    @Column(name = "order_no", length = 30)
    private String orderNo;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected ConversationLogJpaEntity() {}

    static ConversationLogJpaEntity from(ConversationLog log) {
        ConversationLogJpaEntity e = new ConversationLogJpaEntity();
        e.brandId = log.brandId();
        e.conversationId = log.conversationId();
        e.userKey = log.userKey();
        e.stage = log.stage();
        e.role = log.role();
        e.kind = log.kind();
        e.content = log.content();
        e.detail = log.detail();
        e.orderNo = log.orderNo();
        e.createdAt = log.createdAt();
        return e;
    }

    com.greenlink.shopcore.domain.conversation.model.ConversationLog toDomain() {
        return new com.greenlink.shopcore.domain.conversation.model.ConversationLog(id, brandId, conversationId, userKey,
            stage, role, kind, content, detail, orderNo, createdAt);
    }
}

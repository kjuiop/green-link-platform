package com.greenlink.shop.adapter.out.persistence.conversation;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationRole;
import com.greenlink.shopcore.domain.conversation.model.ConversationSummary;
import com.greenlink.shopcore.domain.conversation.model.ConversationSummaryPage;
import com.greenlink.shopcore.domain.conversation.port.ConversationLogRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
class ConversationLogPersistenceAdapter implements ConversationLogRepository {

    private static final int PREVIEW_MAX = 60;
    /** 읽기·해석 줄의 detail 이 실패를 담은 경우(응답 status FAILED, 또는 실패 코드 {"error": ...}) */
    private static final String PROBLEM = "(l.kind in :aiKinds and (l.detail like :failed or l.detail like :error))";
    private static final List<ConversationLogKind> AI_KINDS = List.of(ConversationLogKind.READ_EVENT, ConversationLogKind.INTERPRET);

    private final ConversationLogJpaRepository jpaRepository;
    private final EntityManager em;

    ConversationLogPersistenceAdapter(ConversationLogJpaRepository jpaRepository, EntityManager em) {
        this.jpaRepository = jpaRepository;
        this.em = em;
    }

    @Override
    @Transactional
    public void saveAll(List<ConversationLog> logs) {
        jpaRepository.saveAll(logs.stream().map(ConversationLogJpaEntity::from).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationSummaryPage searchByOrderNos(Long brandId, List<String> orderNos, int page, int size) {
        String where = " where l.brandId = :brandId and l.conversationId in (select o.conversationId"
            + " from ConversationLogJpaEntity o where o.brandId = :brandId and o.orderNo in :orderNos)";

        long total = em.createQuery("select count(distinct l.conversationId) from ConversationLogJpaEntity l" + where,
                Long.class)
            .setParameter("brandId", brandId)
            .setParameter("orderNos", orderNos)
            .getSingleResult();
        if (total == 0) {
            return ConversationSummaryPage.empty(page, size);
        }

        TypedQuery<Object[]> rows = em.createQuery(
            "select l.conversationId, min(l.createdAt), max(l.createdAt), count(l), max(l.orderNo),"
                + " sum(case when " + PROBLEM + " then 1 else 0 end)"
                + " from ConversationLogJpaEntity l" + where
                + " group by l.conversationId order by max(l.createdAt) desc, l.conversationId",
            Object[].class);
        rows.setParameter("brandId", brandId);
        rows.setParameter("orderNos", orderNos);
        rows.setParameter("aiKinds", AI_KINDS);
        rows.setParameter("failed", "%\"status\":\"FAILED\"%");
        rows.setParameter("error", "%\"error\"%");
        rows.setFirstResult(page * size);
        rows.setMaxResults(size);
        List<Object[]> result = rows.getResultList();

        List<String> ids = result.stream().map(r -> (String) r[0]).toList();
        Map<String, String> previews = previews(brandId, ids);
        List<ConversationSummary> items = new ArrayList<>();
        for (Object[] r : result) {
            items.add(new ConversationSummary((String) r[0], (LocalDateTime) r[1], (LocalDateTime) r[2],
                ((Number) r[3]).longValue(), (String) r[4], r[5] == null ? 0 : ((Number) r[5]).longValue(),
                previews.get((String) r[0])));
        }
        return new ConversationSummaryPage(items, total, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean containsOrder(Long brandId, String conversationId, List<String> orderNos) {
        return em.createQuery("select count(l) from ConversationLogJpaEntity l where l.brandId = :brandId"
                    + " and l.conversationId = :conversationId and l.orderNo in :orderNos", Long.class)
            .setParameter("brandId", brandId)
            .setParameter("conversationId", conversationId)
            .setParameter("orderNos", orderNos)
            .getSingleResult() > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationLog> findConversation(Long brandId, String conversationId, int limit) {
        return em.createQuery("select l from ConversationLogJpaEntity l where l.brandId = :brandId"
                    + " and l.conversationId = :conversationId order by l.createdAt asc, l.id asc",
                ConversationLogJpaEntity.class)
            .setParameter("brandId", brandId)
            .setParameter("conversationId", conversationId)
            .setMaxResults(limit)
            .getResultList().stream().map(ConversationLogJpaEntity::toDomain).toList();
    }

    /** 대화별 고객이 처음 남긴 줄(개인정보 안내 확인 제외) */
    private Map<String, String> previews(Long brandId, List<String> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Long> firstIds = em.createQuery("select min(l.id) from ConversationLogJpaEntity l"
                    + " where l.brandId = :brandId and l.conversationId in :ids and l.role = :role and l.kind <> :ack"
                    + " group by l.conversationId", Long.class)
            .setParameter("brandId", brandId)
            .setParameter("ids", ids)
            .setParameter("role", ConversationRole.CUSTOMER)
            .setParameter("ack", ConversationLogKind.NOTICE_ACK)
            .getResultList();
        Map<String, String> previews = new HashMap<>();
        for (ConversationLogJpaEntity e : jpaRepository.findAllById(firstIds)) {
            ConversationLog log = e.toDomain();
            String text = log.content().replaceAll("\\s+", " ").strip();
            previews.put(log.conversationId(), text.length() > PREVIEW_MAX ? text.substring(0, PREVIEW_MAX) + "…" : text);
        }
        return previews;
    }
}

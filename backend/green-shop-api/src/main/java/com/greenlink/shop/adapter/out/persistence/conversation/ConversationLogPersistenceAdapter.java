package com.greenlink.shop.adapter.out.persistence.conversation;

import com.greenlink.shopcore.domain.conversation.model.ConversationLog;
import com.greenlink.shopcore.domain.conversation.model.ConversationLogKind;
import com.greenlink.shopcore.domain.conversation.model.ConversationRole;
import com.greenlink.shopcore.domain.conversation.model.ConversationSearch;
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
    private static final String PROBLEM = "(%1$s.kind in :aiKinds and (%1$s.detail like :failed or %1$s.detail like :error))";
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
    public ConversationSummaryPage searchConversations(Long brandId, ConversationSearch search, int page, int size) {
        StringBuilder where = new StringBuilder(" where l.brandId = :brandId");
        Map<String, Object> params = new HashMap<>();
        params.put("brandId", brandId);
        if (search.keyword() != null) {
            where.append(" and l.conversationId in (select k.conversationId from ConversationLogJpaEntity k")
                .append(" where k.brandId = :brandId and (k.content like :kw escape '\\' or k.orderNo like :kw escape '\\'))");
            params.put("kw", contains(search.keyword()));
        }
        if (search.orderNos() != null) {
            where.append(" and l.conversationId in (select o.conversationId from ConversationLogJpaEntity o")
                .append(" where o.brandId = :brandId and o.orderNo in :orderNos)");
            params.put("orderNos", search.orderNos());
        }
        boolean problemParams = search.problemsOnly();
        if (search.problemsOnly()) {
            where.append(" and l.conversationId in (select p.conversationId from ConversationLogJpaEntity p")
                .append(" where p.brandId = :brandId and ").append(PROBLEM.formatted("p")).append(")");
        }

        TypedQuery<Long> count = em.createQuery(
            "select count(distinct l.conversationId) from ConversationLogJpaEntity l" + where, Long.class);
        bind(count, params, problemParams);
        long total = count.getSingleResult();
        if (total == 0) {
            return ConversationSummaryPage.empty(page, size);
        }

        TypedQuery<Object[]> rows = em.createQuery(
            "select l.conversationId, min(l.createdAt), max(l.createdAt), count(l), max(l.orderNo),"
                + " sum(case when " + PROBLEM.formatted("l") + " then 1 else 0 end)"
                + " from ConversationLogJpaEntity l" + where
                + " group by l.conversationId order by max(l.createdAt) desc, l.conversationId",
            Object[].class);
        bind(rows, params, true);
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

    private static void bind(TypedQuery<?> query, Map<String, Object> params, boolean problemParams) {
        params.forEach(query::setParameter);
        if (problemParams) {
            query.setParameter("aiKinds", AI_KINDS);
            query.setParameter("failed", "%\"status\":\"FAILED\"%");
            query.setParameter("error", "%\"error\"%");
        }
    }

    private static String contains(String raw) {
        return "%" + raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}

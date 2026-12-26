package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shop.adapter.out.persistence.evidence.ShopOrderEvidenceJpaEntity;
import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;

import com.greenlink.shopcore.domain.customer.model.CustomerOrderStats;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderSearch;
import com.greenlink.shopcore.domain.order.model.ShopOrderSort;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
// 발주 연동(ShopOrderHandOffService)은 온우림 호출을 트랜잭션 밖에서 하므로, 읽기·저장이 각자 트랜잭션 안에서 품목(지연 로딩)까지 읽게 한다.
// 바깥 트랜잭션이 있으면 거기에 합류한다.
@Transactional
class ShopOrderPersistenceAdapter implements ShopOrderRepository {

    private static final char ESCAPE = '\\';

    private final ShopOrderJpaRepository jpaRepository;
    private final EntityManager em;

    ShopOrderPersistenceAdapter(ShopOrderJpaRepository jpaRepository, EntityManager em) {
        this.jpaRepository = jpaRepository;
        this.em = em;
    }

    @Override
    public ShopOrder save(ShopOrder order) {
        ShopOrderJpaEntity entity;
        if (order.getId() == null) {
            entity = ShopOrderJpaEntity.from(order);
        } else {
            entity = jpaRepository.findById(order.getId()).orElseThrow();
            entity.apply(order);
        }
        // 저장 즉시 flush 해 @Version 이 올라간 값을 돌려준다(#1127) — 응답 버전으로 이어서 고칠 때 거짓 충돌이 없게
        return jpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public Optional<ShopOrder> findByBrandIdAndOrderNo(Long brandId, String orderNo) {
        return jpaRepository.findByBrandIdAndOrderNo(brandId, orderNo).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public Optional<ShopOrder> findByBrandIdAndIdempotencyKey(Long brandId, String idempotencyKey) {
        return jpaRepository.findByBrandIdAndIdempotencyKey(brandId, idempotencyKey).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public Optional<ShopOrder> findByIdAndBrandId(Long id, Long brandId) {
        return jpaRepository.findByIdAndBrandId(id, brandId).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public List<ShopOrder> findAllByBrandIdAndIdIn(Long brandId, Collection<Long> ids) {
        return jpaRepository.findAllByBrandIdAndIdIn(brandId, ids).stream().map(ShopOrderJpaEntity::toDomain).toList();
    }

    @Override
    public ShopOrderPage search(Long brandId, ShopOrderSearch search, int page, int size) {
        // 정렬은 Specification 의 orderBy(미확인 먼저는 CASE 식이라 Sort 로 못 쓴다). 건수 쿼리에는 붙이지 않는다
        Specification<ShopOrderJpaEntity> filter = searchSpec(brandId, search);
        Specification<ShopOrderJpaEntity> sorted = (root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(orderBy(root, cb, search.sort()));
            }
            return filter.toPredicate(root, query, cb);
        };
        Page<ShopOrderJpaEntity> result = jpaRepository.findAll(sorted, PageRequest.of(page, size));
        return new ShopOrderPage(result.getContent().stream().map(ShopOrderJpaEntity::toDomain).toList(),
            result.getTotalElements(), page, size);
    }

    @Override
    public long count(Long brandId, ShopOrderSearch search) {
        return jpaRepository.count(searchSpec(brandId, search));
    }

    @Override
    public long sumAmount(Long brandId, ShopOrderSearch search) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> q = cb.createQuery(Long.class);
        Root<ShopOrderJpaEntity> root = q.from(ShopOrderJpaEntity.class);
        q.select(cb.coalesce(cb.sum(root.<Long>get("totalAmount")), 0L));
        q.where(searchSpec(brandId, search).toPredicate(root, q, cb));
        Long sum = em.createQuery(q).getSingleResult();
        return sum == null ? 0 : sum;
    }

    @Override
    public long countUnchecked(Long brandId) {
        return jpaRepository.count((root, query, cb) ->
            cb.and(cb.equal(root.get("brandId"), brandId), uncheckedPredicate(root, cb)));
    }

    /** {@link ShopOrder#isUnchecked} 와 같은 기준 */
    private static Predicate uncheckedPredicate(Root<ShopOrderJpaEntity> root, CriteriaBuilder cb) {
        return cb.and(cb.isNull(root.get("checkedAt")),
            cb.not(root.get("status").in(ShopOrderStatus.PAYMENT_PENDING, ShopOrderStatus.EXPIRED)));
    }

    /** 미확인 먼저 → sort(배송 가까운 순 / 최신 접수순) → id */
    private static List<Order> orderBy(Root<ShopOrderJpaEntity> root, CriteriaBuilder cb, ShopOrderSort sort) {
        Expression<Integer> uncheckedFirst = cb.<Integer>selectCase().when(uncheckedPredicate(root, cb), 0).otherwise(1);
        List<Order> orders = new ArrayList<>();
        orders.add(cb.asc(uncheckedFirst));
        if (sort == ShopOrderSort.DELIVERY_SOON) {
            orders.add(cb.asc(root.get("deliveryAt")));
            orders.add(cb.asc(root.get("id")));
        } else {
            orders.add(cb.desc(root.get("createdAt")));
            orders.add(cb.desc(root.get("id")));
        }
        return orders;
    }

    @Override
    public long countCreatedSince(Long brandId, LocalDateTime from) {
        return jpaRepository.countByBrandIdAndCreatedAtGreaterThanEqual(brandId, from);
    }

    @Override
    public long sumAmountCreatedSince(Long brandId, LocalDateTime from, Collection<ShopOrderStatus> statuses) {
        return jpaRepository.sumAmountCreatedSince(brandId, from, statuses);
    }

    private static Specification<ShopOrderJpaEntity> searchSpec(Long brandId, ShopOrderSearch search) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("brandId"), brandId));
            if (search.status() != null) {
                where.add(cb.equal(root.get("status"), search.status()));
            }
            if (search.progress() != null) {
                where.add(progressPredicate(root, cb, search.progress(), search.now()));
            }
            if (search.orderStatus() != null) {
                where.add(cb.equal(root.get("orderStatus"), search.orderStatus()));
            }
            if (search.channel() != null) {
                where.add(cb.equal(root.get("channel"), search.channel()));
            }
            if (search.deliveryFrom() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("deliveryAt"), search.deliveryFrom().atStartOfDay()));
            }
            if (search.deliveryTo() != null) {
                where.add(cb.lessThan(root.get("deliveryAt"), search.deliveryTo().plusDays(1).atStartOfDay()));
            }
            if (search.uncheckedOnly()) {
                where.add(uncheckedPredicate(root, cb));
            }
            if (search.evidencePendingOnly()) {
                // 증빙 미처리(#1200): 처리 행(발행완료·발행 불필요)이 없고 취소되지 않은 주문
                var done = query.subquery(Long.class);
                var ev = done.from(ShopOrderEvidenceJpaEntity.class);
                done.select(ev.get("orderId")).where(cb.equal(ev.get("orderId"), root.get("id")),
                    ev.get("status").in(EvidenceStatus.ISSUED, EvidenceStatus.NOT_REQUIRED));
                where.add(cb.not(cb.exists(done)));
                where.add(cb.notEqual(root.get("orderStatus"), ShopCustomerOrderStatus.CANCELLED));
            }
            String kw = search.keyword() == null ? "" : search.keyword().trim();
            if (!kw.isEmpty()) {
                List<Predicate> any = new ArrayList<>();
                any.add(cb.like(root.get("orderNo"), contains(kw.toUpperCase(Locale.ROOT)), ESCAPE));
                any.add(cb.like(root.get("ordererName"), contains(kw), ESCAPE));
                any.add(cb.like(root.get("receiverName"), contains(kw), ESCAPE));
                any.add(cb.like(root.get("placeName"), contains(kw), ESCAPE));
                String digits = kw.replaceAll("\\D", "");
                if (!digits.isEmpty()) {
                    any.add(cb.like(root.get("ordererPhone"), contains(digits), ESCAPE));
                }
                where.add(cb.or(any.toArray(new Predicate[0])));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    private static String contains(String raw) {
        return "%" + raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    @Override
    public boolean existsByBrandIdAndOrderNo(Long brandId, String orderNo) {
        return jpaRepository.existsByBrandIdAndOrderNo(brandId, orderNo);
    }

    @Override
    public Optional<ShopOrder> findByIdForUpdate(Long id) {
        return jpaRepository.findByIdForUpdate(id).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public Optional<ShopOrder> findById(Long id) {
        return jpaRepository.findById(id).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public List<ShopOrder> findDueForOnurim(LocalDateTime now, int limit) {
        return jpaRepository
            .findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(ShopOrderStatus.PAID, now,
                PageRequest.of(0, limit))
            .stream().map(ShopOrderJpaEntity::toDomain).toList();
    }

    @Override
    public java.util.Map<Long, CustomerOrderStats> statsByCustomer(Collection<Long> customerIds,
                                                                   Collection<ShopOrderStatus> statuses) {
        if (customerIds.isEmpty()) {
            return java.util.Map.of();
        }
        java.util.Map<Long, CustomerOrderStats> result = new java.util.HashMap<>();
        for (Object[] row : jpaRepository.statsByCustomer(customerIds, statuses)) {
            result.put((Long) row[0], new CustomerOrderStats(((Number) row[1]).longValue(), ((Number) row[2]).longValue()));
        }
        return result;
    }

    @Override
    public List<ShopOrder> findRecentByCustomer(Long brandId, Long customerId, int limit) {
        return jpaRepository.findByBrandIdAndCustomerIdOrderByCreatedAtDescIdDesc(brandId, customerId,
            PageRequest.of(0, limit)).stream().map(ShopOrderJpaEntity::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.greenlink.shopcore.domain.order.model.OrdererRecord> findRecentOrderers(Long brandId,
                                                                                              Long customerId,
                                                                                              int limit) {
        return jpaRepository.findOrderers(brandId, customerId, PageRequest.of(0, limit));
    }

    @Override
    public int moveToCustomer(Long brandId, Long fromCustomerId, Long toCustomerId) {
        return jpaRepository.moveToCustomer(brandId, fromCustomerId, toCustomerId);
    }

    @Override
    public List<ShopOrder> findProgressDue(LocalDateTime from, LocalDateTime to, LocalDateTime checkedBefore, int limit) {
        Specification<ShopOrderJpaEntity> spec = (root, query, cb) -> cb.and(
            cb.equal(root.get("status"), ShopOrderStatus.ORDERED),
            // 수주거절도 계속 조회 — 수주사를 바꿔 되살아날 수 있다(#1070). 배송 완료·취소만 멈춘다
            cb.or(cb.isNull(root.get("onurimStatus")),
                root.get("onurimStatus").in(OnurimProgress.PENDING, OnurimProgress.ACCEPTED, OnurimProgress.REJECTED)),
            cb.between(root.get("deliveryAt"), from, to),
            cb.or(cb.isNull(root.get("onurimCheckedAt")), cb.lessThanOrEqualTo(root.get("onurimCheckedAt"), checkedBefore)));
        return jpaRepository.findAll(spec, PageRequest.of(0, limit, Sort.by(Sort.Direction.ASC, "onurimCheckedAt")))
            .getContent().stream().map(ShopOrderJpaEntity::toDomain).toList();
    }

    @Override
    public List<ShopOrder> findSameDayForDuplicate(Long brandId, LocalDateTime from, LocalDateTime to, int limit) {
        Specification<ShopOrderJpaEntity> spec = (root, query, cb) -> cb.and(
            cb.equal(root.get("brandId"), brandId),
            cb.greaterThanOrEqualTo(root.get("deliveryAt"), from),
            cb.lessThan(root.get("deliveryAt"), to),
            cb.notEqual(root.get("orderStatus"), ShopCustomerOrderStatus.CANCELLED),
            cb.not(root.get("status").in(ShopOrderStatus.PAYMENT_PENDING, ShopOrderStatus.EXPIRED)));
        return jpaRepository.findAll(spec, PageRequest.of(0, limit, Sort.by("deliveryAt", "id")))
            .getContent().stream().map(ShopOrderJpaEntity::toDomain).toList();
    }

    /** {@link ShopOrderProgressFilter#matches} 와 같은 규칙 */
    static Predicate progressPredicate(Root<ShopOrderJpaEntity> root, CriteriaBuilder cb,
                                       ShopOrderProgressFilter filter, LocalDateTime now) {
        Path<String> onurim = root.get("onurimStatus");
        Predicate ordered = cb.equal(root.get("status"), ShopOrderStatus.ORDERED);
        Predicate notFinal = cb.or(cb.isNull(onurim), onurim.in(OnurimProgress.PENDING, OnurimProgress.ACCEPTED));
        Predicate delayed = cb.and(ordered, notFinal, cb.lessThan(root.get("deliveryAt"), now));
        Predicate rejected = cb.and(ordered, onurim.in(OnurimProgress.REJECTED, OnurimProgress.CANCELLED));
        return switch (filter) {
            case DELAYED -> delayed;
            case REJECTED_OR_CANCELLED -> rejected;
            case ATTENTION -> cb.and(cb.notEqual(root.get("orderStatus"), ShopCustomerOrderStatus.CANCELLED),
                cb.or(cb.equal(root.get("status"), ShopOrderStatus.ORDER_FAILED), rejected, delayed));
            case WAITING -> cb.and(ordered, cb.or(cb.isNull(onurim), cb.equal(onurim, OnurimProgress.PENDING)));
            case PREPARING -> cb.and(ordered, cb.equal(onurim, OnurimProgress.ACCEPTED));
        };
    }

    @Override
    public List<ShopOrder> findPendingExpired(LocalDateTime now) {
        return jpaRepository
            .findTop500ByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAsc(ShopOrderStatus.PAYMENT_PENDING, now)
            .stream().map(ShopOrderJpaEntity::toDomain).toList();
    }
}

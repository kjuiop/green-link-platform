package com.greenlink.shop.adapter.out.persistence.order;

import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderPage;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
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

    ShopOrderPersistenceAdapter(ShopOrderJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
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
        return jpaRepository.save(entity).toDomain();
    }

    @Override
    public Optional<ShopOrder> findByBrandIdAndOrderNo(Long brandId, String orderNo) {
        return jpaRepository.findByBrandIdAndOrderNo(brandId, orderNo).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public Optional<ShopOrder> findByIdAndBrandId(Long id, Long brandId) {
        return jpaRepository.findByIdAndBrandId(id, brandId).map(ShopOrderJpaEntity::toDomain);
    }

    @Override
    public ShopOrderPage search(Long brandId, ShopOrderStatus status, String keyword, int page, int size) {
        Specification<ShopOrderJpaEntity> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("brandId"), brandId));
            if (status != null) {
                where.add(cb.equal(root.get("status"), status));
            }
            String kw = keyword == null ? "" : keyword.trim();
            if (!kw.isEmpty()) {
                List<Predicate> any = new ArrayList<>();
                any.add(cb.like(root.get("orderNo"), contains(kw.toUpperCase(Locale.ROOT)), ESCAPE));
                any.add(cb.like(root.get("ordererName"), contains(kw), ESCAPE));
                String digits = kw.replaceAll("\\D", "");
                if (!digits.isEmpty()) {
                    any.add(cb.like(root.get("ordererPhone"), contains(digits), ESCAPE));
                }
                where.add(cb.or(any.toArray(new Predicate[0])));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
        Page<ShopOrderJpaEntity> result = jpaRepository.findAll(spec,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        return new ShopOrderPage(result.getContent().stream().map(ShopOrderJpaEntity::toDomain).toList(),
            result.getTotalElements(), page, size);
    }

    private static String contains(String raw) {
        return "%" + raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    @Override
    public boolean existsByBrandIdAndOrderNo(Long brandId, String orderNo) {
        return jpaRepository.existsByBrandIdAndOrderNo(brandId, orderNo);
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
    public List<ShopOrder> findProgressDue(LocalDateTime from, LocalDateTime to, LocalDateTime checkedBefore, int limit) {
        Specification<ShopOrderJpaEntity> spec = (root, query, cb) -> cb.and(
            cb.equal(root.get("status"), ShopOrderStatus.ORDERED),
            cb.or(cb.isNull(root.get("onurimStatus")),
                root.get("onurimStatus").in(OnurimProgress.PENDING, OnurimProgress.ACCEPTED)),
            cb.between(root.get("deliveryAt"), from, to),
            cb.or(cb.isNull(root.get("onurimCheckedAt")), cb.lessThanOrEqualTo(root.get("onurimCheckedAt"), checkedBefore)));
        return jpaRepository.findAll(spec, PageRequest.of(0, limit, Sort.by(Sort.Direction.ASC, "onurimCheckedAt")))
            .getContent().stream().map(ShopOrderJpaEntity::toDomain).toList();
    }

    @Override
    public List<ShopOrder> findPendingExpired(LocalDateTime now) {
        return jpaRepository
            .findTop500ByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAsc(ShopOrderStatus.PAYMENT_PENDING, now)
            .stream().map(ShopOrderJpaEntity::toDomain).toList();
    }
}

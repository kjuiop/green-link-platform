package com.greenlink.shop.adapter.out.persistence.ownproduct;

import com.greenlink.shopcore.domain.ownproduct.model.OwnProduct;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductFilter;
import com.greenlink.shopcore.domain.ownproduct.model.OwnProductPage;
import com.greenlink.shopcore.domain.ownproduct.port.OwnProductRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@Transactional
class OwnProductPersistenceAdapter implements OwnProductRepository {

    private static final char ESCAPE = '\\';

    private final OwnProductJpaRepository jpaRepository;

    OwnProductPersistenceAdapter(OwnProductJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public OwnProduct save(OwnProduct product) {
        OwnProductJpaEntity entity;
        if (product.getId() == null) {
            entity = OwnProductJpaEntity.from(product);
        } else {
            entity = jpaRepository.findById(product.getId()).orElseThrow();
            entity.apply(product);
        }
        // 바로 반영해 상품코드 유니크 충돌을 여기서 드러낸다
        return jpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OwnProduct> findByIdAndBrandId(Long id, Long brandId) {
        return jpaRepository.findByIdAndBrandId(id, brandId).map(OwnProductJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OwnProduct> findAllByIdInAndBrandId(Collection<Long> ids, Long brandId) {
        return jpaRepository.findAllByIdInAndBrandId(ids, brandId).stream().map(OwnProductJpaEntity::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByBrandIdAndCode(Long brandId, String code) {
        return jpaRepository.existsByBrandIdAndCode(brandId, code);
    }

    @Override
    @Transactional(readOnly = true)
    public OwnProductPage search(Long brandId, OwnProductFilter filter, int page, int size) {
        Specification<OwnProductJpaEntity> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("brandId"), brandId));
            if (filter.category() != null) {
                where.add(cb.equal(root.get("category"), filter.category()));
            }
            if (filter.priceBand() != null) {
                where.add(cb.equal(root.get("priceBand"), filter.priceBand()));
            }
            if (filter.active() != null) {
                where.add(cb.equal(root.get("active"), filter.active()));
            }
            String kw = filter.keyword() == null ? "" : filter.keyword().trim();
            if (!kw.isEmpty()) {
                String like = contains(kw);
                where.add(cb.or(cb.like(root.get("name"), like, ESCAPE), cb.like(root.get("code"), like, ESCAPE),
                    cb.like(root.get("spec"), like, ESCAPE)));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
        Sort sort = Sort.by(Sort.Order.desc("active"), Sort.Order.asc("name"), Sort.Order.desc("id"));
        Page<OwnProductJpaEntity> result = jpaRepository.findAll(spec, PageRequest.of(page, size, sort));
        return new OwnProductPage(result.getContent().stream().map(OwnProductJpaEntity::toDomain).toList(),
            result.getTotalElements(), page, size);
    }

    private static String contains(String raw) {
        return "%" + raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}

package com.greenlink.admin.adapter.out.persistence.product;

import com.greenlink.core.domain.product.model.ProductCategoryFilter;

import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductFilter;
import com.greenlink.core.domain.product.model.ProductSizeFilter;
import com.greenlink.core.domain.product.port.ProductRepository;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static com.greenlink.admin.adapter.out.persistence.company.QCompanyJpaEntity.companyJpaEntity;
import static com.greenlink.admin.adapter.out.persistence.product.QBaseProductJpaEntity.baseProductJpaEntity;
import static com.greenlink.admin.adapter.out.persistence.product.QProductJpaEntity.productJpaEntity;

@Component
public class ProductRepositoryAdapter implements ProductRepository {

    private final ProductJpaRepository jpaRepository;
    private final JPAQueryFactory queryFactory;

    public ProductRepositoryAdapter(ProductJpaRepository jpaRepository, JPAQueryFactory queryFactory) {
        this.jpaRepository = jpaRepository;
        this.queryFactory = queryFactory;
    }

    @Override
    public Product save(Product product) {
        return jpaRepository.save(ProductJpaEntity.from(product)).toDomain();
    }

    @Override
    public List<Product> saveAll(List<Product> products) {
        return jpaRepository.saveAll(products.stream().map(ProductJpaEntity::from).toList())
                .stream().map(ProductJpaEntity::toDomain).toList();
    }

    @Override
    public Optional<Product> findByIdAndCompanyId(Long id, Long companyId) {
        return jpaRepository.findByIdAndCompanyId(id, companyId).map(ProductJpaEntity::toDomain);
    }

    @Override
    public Page<Product> search(Long companyId, String keyword, ProductCategoryFilter categoryFilter, boolean enabledOnly,
                                Pageable pageable) {
        String normalized = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return jpaRepository.search(companyId, normalized, ProductCategoryFilter.categoryOf(categoryFilter),
                ProductCategoryFilter.noneOnlyOf(categoryFilter), enabledOnly, pageable).map(ProductJpaEntity::toDomain);
    }

    @Override
    public List<Product> findAllByBaseProductId(Long baseProductId) {
        return jpaRepository.findAllByBaseProductId(baseProductId).stream().map(ProductJpaEntity::toDomain).toList();
    }

    @Override
    public List<Product> findAllEnabledByCompanyId(Long companyId) {
        return jpaRepository.findAllEnabledByCompanyId(companyId).stream()
                .map(ProductJpaEntity::toDomain).toList();
    }

    @Override
    public List<Long> findBaseProductIdsByCompanyId(Long companyId) {
        return jpaRepository.findBaseProductIdsByCompanyId(companyId);
    }

    @Override
    public List<Product> findAllOwnedIncludingDeletedAfterId(long afterId, int limit) {
        return jpaRepository.findOwnedIncludingDeletedAfterId(afterId, PageRequest.of(0, limit))
                .stream().map(ProductJpaEntity::toDomain).toList();
    }

    @Override
    public List<Product> findDeletedBaseCopiesByCompanyId(Long companyId) {
        return jpaRepository.findDeletedBaseCopiesByCompanyId(companyId).stream().map(ProductJpaEntity::toDomain).toList();
    }

    @Override
    public List<VendorMatch> findVendorMatches(ProductCategory category, ProductFilter filter, Long baseProductId,
                                               String keyword) {
        BooleanBuilder where = new BooleanBuilder();
        where.and(productJpaEntity.enabled.isTrue());
        where.and(productJpaEntity.isDeleted.isFalse());
        where.and(productJpaEntity.companyId.isNotNull());
        if (category != null) where.and(productJpaEntity.category.eq(category));
        if (baseProductId != null) where.and(productJpaEntity.baseProductId.eq(baseProductId));
        boolean byOrderPrice = false;
        if (filter != null && filter.size() != null) {
            where.and(sizeCondition(filter.size()));
        } else if (filter != null && filter.band() != null) {
            // 발주 화면 가격(상품 가격 + 수주사 수수료) 기준
            NumberExpression<Long> orderPrice = productJpaEntity.price.add(companyJpaEntity.vendorFee);
            where.and(orderPrice.goe(filter.band().getMin()));
            if (filter.band().getMaxExclusive() != null) where.and(orderPrice.lt(filter.band().getMaxExclusive()));
            byOrderPrice = true;
        } else if (filter != null && filter.ceiling() != null) {
            where.and(productJpaEntity.price.add(companyJpaEntity.vendorFee).loe(filter.ceiling()));
            byOrderPrice = true;
        }
        if (keyword != null && !keyword.isBlank()) where.and(productJpaEntity.name.containsIgnoreCase(keyword.trim()));

        JPAQuery<Tuple> query = queryFactory
                .select(productJpaEntity.companyId, productJpaEntity.id.count(), productJpaEntity.price.min())
                .from(productJpaEntity);
        if (byOrderPrice) {
            query.join(companyJpaEntity).on(companyJpaEntity.id.eq(productJpaEntity.companyId));
        }
        List<Tuple> rows = query.where(where).groupBy(productJpaEntity.companyId).fetch();
        return rows.stream()
                .map(t -> new VendorMatch(t.get(productJpaEntity.companyId),
                        t.get(productJpaEntity.id.count()), t.get(productJpaEntity.price.min())))
                .toList();
    }

    /**
     * 관엽 크기: 기본상품 복사본은 그 기본상품의 분류, 자체상품(연결 없음)은 자기 분류. 미분류는 양쪽 다 분류가 없는 것.
     */
    private BooleanExpression sizeCondition(ProductSizeFilter size) {
        BooleanBuilder base = new BooleanBuilder(baseProductJpaEntity.category.eq(ProductCategory.INDOOR));
        base.and(size.unclassified() ? baseProductJpaEntity.sizeClass.isNull()
                : baseProductJpaEntity.sizeClass.eq(size.size()));
        BooleanExpression copy = productJpaEntity.baseProductId.in(
                JPAExpressions.select(baseProductJpaEntity.id).from(baseProductJpaEntity).where(base));
        BooleanExpression own = productJpaEntity.baseProductId.isNull().and(size.unclassified()
                ? productJpaEntity.sizeClass.isNull() : productJpaEntity.sizeClass.eq(size.size()));
        return copy.or(own);
    }
}

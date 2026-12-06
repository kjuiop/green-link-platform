package com.greenlink.admin.adapter.out.persistence.product;

import com.greenlink.admin.adapter.out.persistence.BaseJpaEntity;
import com.greenlink.core.domain.product.model.Product;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductSize;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "products")
public class ProductJpaEntity extends BaseJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "base_product_id")
    private Long baseProductId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private long price;

    @Column(length = 500)
    private String memo;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean enabled = true;

    // VARCHAR: MySQL ENUM 이면 새 값(분재 등)을 ddl-auto 가 추가하지 못한다
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20)")
    private ProductCategory category;

    /** 관엽 크기 분류 — 자체상품만(기본상품 복사본은 기본상품 분류를 따른다) */
    @Enumerated(EnumType.STRING)
    @Column(name = "size_class", length = 20, columnDefinition = "VARCHAR(20)")
    private ProductSize sizeClass;

    @Column(name = "is_deleted", nullable = false, columnDefinition = "TINYINT(1) DEFAULT 0")
    private boolean isDeleted;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    protected ProductJpaEntity() {}

    public static ProductJpaEntity from(Product product) {
        ProductJpaEntity e = new ProductJpaEntity();
        e.id = product.getId();
        e.companyId = product.getCompanyId();
        e.baseProductId = product.getBaseProductId();
        e.name = product.getName();
        e.price = product.getPrice();
        e.memo = product.getMemo();
        e.sortOrder = product.getSortOrder();
        e.enabled = product.isEnabled();
        e.category = product.getCategory();
        e.sizeClass = product.getSizeClass();
        e.isDeleted = product.isDeleted();
        e.deletedAt = product.getDeletedAt();
        return e;
    }

    public Product toDomain() {
        return Product.of(id, companyId, baseProductId, name, price, memo,
                getCreatedAt() != null ? getCreatedAt().toString() : null, sortOrder, enabled, category,
                isDeleted, deletedAt).withSizeClass(sizeClass);
    }
}

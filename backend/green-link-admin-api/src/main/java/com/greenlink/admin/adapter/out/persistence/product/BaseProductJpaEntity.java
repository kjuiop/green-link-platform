package com.greenlink.admin.adapter.out.persistence.product;

import com.greenlink.admin.adapter.out.persistence.BaseJpaEntity;
import com.greenlink.core.domain.product.model.BaseProduct;
import com.greenlink.core.domain.product.model.ProductCategory;
import com.greenlink.core.domain.product.model.ProductSize;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "base_products")
public class BaseProductJpaEntity extends BaseJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private long price;

    @Column(length = 500)
    private String memo;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    // VARCHAR: MySQL ENUM 이면 새 값(분재 등)을 ddl-auto 가 추가하지 못한다
    @Enumerated(EnumType.STRING)
    @Column(length = 20, columnDefinition = "VARCHAR(20)")
    private ProductCategory category;

    /** 관엽 크기 분류(관엽만, 미분류면 null) */
    @Enumerated(EnumType.STRING)
    @Column(name = "size_class", length = 20)
    private ProductSize sizeClass;

    @Column(name = "is_deleted", nullable = false, columnDefinition = "TINYINT(1) DEFAULT 0")
    private boolean isDeleted;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    protected BaseProductJpaEntity() {}

    public static BaseProductJpaEntity from(BaseProduct product) {
        BaseProductJpaEntity e = new BaseProductJpaEntity();
        e.id = product.getId();
        e.name = product.getName();
        e.price = product.getPrice();
        e.memo = product.getMemo();
        e.sortOrder = product.getSortOrder();
        e.category = product.getCategory();
        e.sizeClass = product.getSizeClass();
        e.isDeleted = product.isDeleted();
        e.deletedAt = product.getDeletedAt();
        return e;
    }

    public BaseProduct toDomain() {
        return BaseProduct.of(id, name, price, memo,
                getCreatedAt() != null ? getCreatedAt().toString() : null, sortOrder, category,
                isDeleted, deletedAt).withSizeClass(sizeClass);
    }
}

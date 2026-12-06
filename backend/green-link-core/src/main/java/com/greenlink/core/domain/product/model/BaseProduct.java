package com.greenlink.core.domain.product.model;

import java.time.LocalDateTime;

public class BaseProduct {

    private Long id;
    private String name;
    private long price;
    private String memo;
    private String createdAt;
    private int sortOrder;
    private ProductCategory category;
    /** 관엽만. 다른 종류는 항상 null */
    private ProductSize sizeClass;
    private boolean deleted;
    private LocalDateTime deletedAt;

    private BaseProduct() {}

    public static BaseProduct create(String name, long price, String memo, int sortOrder, ProductCategory category) {
        return create(name, price, memo, sortOrder, category, null);
    }

    public static BaseProduct create(String name, long price, String memo, int sortOrder, ProductCategory category,
                                     ProductSize sizeClass) {
        requireNonNegative(price);
        requireCategory(category);
        BaseProduct p = new BaseProduct();
        p.name = name;
        p.price = price;
        p.memo = memo;
        p.sortOrder = sortOrder;
        p.category = category;
        p.sizeClass = sizeFor(category, sizeClass);
        return p;
    }

    public static BaseProduct of(Long id, String name, long price, String memo, String createdAt, int sortOrder,
                                 ProductCategory category, boolean deleted, LocalDateTime deletedAt) {
        BaseProduct p = new BaseProduct();
        p.id = id;
        p.name = name;
        p.price = price;
        p.memo = memo;
        p.createdAt = createdAt;
        p.sortOrder = sortOrder;
        p.category = category;
        p.deleted = deleted;
        p.deletedAt = deletedAt;
        return p;
    }

    /** 저장된 값 복원용 */
    public BaseProduct withSizeClass(ProductSize sizeClass) {
        this.sizeClass = sizeClass;
        return this;
    }

    public void update(String name, long price, String memo, int sortOrder, ProductCategory category) {
        update(name, price, memo, sortOrder, category, null);
    }

    /** 종류가 관엽이 아니면 크기 분류는 비운다 */
    public void update(String name, long price, String memo, int sortOrder, ProductCategory category,
                       ProductSize sizeClass) {
        requireNonNegative(price);
        requireCategory(category);
        this.name = name;
        this.price = price;
        this.memo = memo;
        this.sortOrder = sortOrder;
        this.category = category;
        this.sizeClass = sizeFor(category, sizeClass);
    }

    public void softDelete(LocalDateTime now) {
        if (deleted) return;
        this.deleted = true;
        this.deletedAt = now;
    }

    private static ProductSize sizeFor(ProductCategory category, ProductSize sizeClass) {
        return ProductSize.appliesTo(category) ? sizeClass : null;
    }

    private static void requireCategory(ProductCategory category) {
        if (category == null) throw new IllegalArgumentException("상품 종류는 필수입니다.");
    }

    private static void requireNonNegative(long price) {
        if (price < 0) throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public long getPrice() { return price; }
    public String getMemo() { return memo; }
    public String getCreatedAt() { return createdAt; }
    public int getSortOrder() { return sortOrder; }
    public ProductCategory getCategory() { return category; }
    public ProductSize getSizeClass() { return sizeClass; }
    public boolean isDeleted() { return deleted; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
}

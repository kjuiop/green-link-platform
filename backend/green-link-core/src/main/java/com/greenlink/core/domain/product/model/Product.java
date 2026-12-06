package com.greenlink.core.domain.product.model;

import com.greenlink.core.global.exception.BusinessException;
import com.greenlink.core.global.exception.product.ProductErrorCode;

import java.time.LocalDateTime;
import java.util.Objects;

public class Product {

    private Long id;
    private Long companyId;
    private Long baseProductId;
    private String name;
    private long price;
    private String memo;
    private String createdAt;
    private int sortOrder;
    private boolean enabled;
    private ProductCategory category;
    /** 관엽 크기 분류 — 자체상품만 저장(기본상품 복사본은 기본상품 분류를 따르므로 null) */
    private ProductSize sizeClass;
    private boolean deleted;
    private LocalDateTime deletedAt;

    private Product() {}

    public static Product createOwn(Long companyId, String name, long price, String memo, int sortOrder,
                                    ProductCategory category) {
        return createOwn(companyId, name, price, memo, sortOrder, category, null);
    }

    public static Product createOwn(Long companyId, String name, long price, String memo, int sortOrder,
                                    ProductCategory category, ProductSize sizeClass) {
        if (companyId == null) throw new IllegalArgumentException("수주사 상품은 소속 회사가 필요합니다.");
        requireNonNegative(price);
        requireCategory(category);
        Product p = new Product();
        p.companyId = companyId;
        p.name = name;
        p.price = price;
        p.memo = memo;
        p.sortOrder = sortOrder;
        p.category = category;
        p.sizeClass = sizeFor(category, sizeClass);
        p.enabled = true;
        return p;
    }

    public static Product copyOf(Long companyId, BaseProduct base) {
        if (companyId == null) throw new IllegalArgumentException("수주사 상품은 소속 회사가 필요합니다.");
        Product p = new Product();
        p.companyId = companyId;
        p.baseProductId = base.getId();
        p.name = base.getName();
        p.price = base.getPrice();
        p.memo = base.getMemo();
        p.sortOrder = base.getSortOrder();
        p.category = base.getCategory();
        p.enabled = true;
        return p;
    }

    public static Product of(Long id, Long companyId, Long baseProductId, String name, long price,
                             String memo, String createdAt, int sortOrder, boolean enabled,
                             ProductCategory category, boolean deleted, LocalDateTime deletedAt) {
        Product p = new Product();
        p.id = id;
        p.companyId = companyId;
        p.baseProductId = baseProductId;
        p.name = name;
        p.price = price;
        p.memo = memo;
        p.createdAt = createdAt;
        p.sortOrder = sortOrder;
        p.enabled = enabled;
        p.category = category;
        p.deleted = deleted;
        p.deletedAt = deletedAt;
        return p;
    }

    public boolean isBaseCopy() { return baseProductId != null; }

    public boolean isOwnedBy(Long companyId) { return Objects.equals(this.companyId, companyId); }

    public void update(String name, long price, String memo, int sortOrder, ProductCategory category) {
        update(name, price, memo, sortOrder, category, null);
    }

    public void update(String name, long price, String memo, int sortOrder, ProductCategory category,
                       ProductSize sizeClass) {
        requireOwn();
        requireNonNegative(price);
        requireCategory(category);
        this.name = name;
        this.price = price;
        this.memo = memo;
        this.sortOrder = sortOrder;
        this.category = category;
        this.sizeClass = sizeFor(category, sizeClass);
    }

    /** 영속 계층 복원용 */
    public Product withSizeClass(ProductSize sizeClass) {
        this.sizeClass = sizeClass;
        return this;
    }

    private static ProductSize sizeFor(ProductCategory category, ProductSize size) {
        return ProductSize.appliesTo(category) ? size : null;
    }

    public void changeSetting(long price, boolean enabled) {
        requireNonNegative(price);
        this.price = price;
        this.enabled = enabled;
    }

    public void applyBaseUpdate(BaseProduct base) {
        this.name = base.getName();
        this.memo = base.getMemo();
        this.sortOrder = base.getSortOrder();
        this.category = base.getCategory();
    }

    public void softDelete(LocalDateTime now) {
        if (deleted) return;
        this.deleted = true;
        this.deletedAt = now;
    }

    public void restore() {
        this.deleted = false;
        this.deletedAt = null;
    }

    public void requireOwn() {
        if (isBaseCopy()) throw new BusinessException(ProductErrorCode.PRODUCT_BASE_COPY_READONLY);
    }

    private static void requireCategory(ProductCategory category) {
        if (category == null) throw new IllegalArgumentException("상품 종류는 필수입니다.");
    }

    private static void requireNonNegative(long price) {
        if (price < 0) throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public Long getBaseProductId() { return baseProductId; }
    public String getName() { return name; }
    public long getPrice() { return price; }
    public String getMemo() { return memo; }
    public String getCreatedAt() { return createdAt; }
    public int getSortOrder() { return sortOrder; }
    public boolean isEnabled() { return enabled; }
    public ProductCategory getCategory() { return category; }
    public ProductSize getSizeClass() { return sizeClass; }
    public boolean isDeleted() { return deleted; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
}

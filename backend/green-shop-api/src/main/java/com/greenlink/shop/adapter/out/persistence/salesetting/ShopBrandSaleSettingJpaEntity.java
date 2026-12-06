package com.greenlink.shop.adapter.out.persistence.salesetting;

import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_brand_sale_settings",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_brand_sale_settings_brand_onurim",
        columnNames = {"brand_id", "onurim_product_id"}),
    indexes = {
        @Index(name = "idx_shop_brand_sale_settings_vendor", columnList = "brand_id, vendor_company_id"),
        @Index(name = "idx_shop_brand_sale_settings_exposed", columnList = "brand_id, display_yn, sellable")
    })
public class ShopBrandSaleSettingJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "onurim_product_id", nullable = false)
    private Long onurimProductId;

    @Column(name = "vendor_company_id", nullable = false)
    private Long vendorCompanyId;

    @Column(name = "sale_price")
    private Long salePrice;

    @Column(name = "display_yn", nullable = false, columnDefinition = "TINYINT(1) DEFAULT 0")
    private boolean displayYn;

    @Column(name = "vendor_name", nullable = false, length = 100)
    private String vendorName;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 50)
    private String category;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(length = 1000)
    private String memo;

    @Column(name = "onurim_price", nullable = false)
    private long onurimPrice;

    @Column(name = "onurim_enabled", nullable = false, columnDefinition = "TINYINT(1) DEFAULT 1")
    private boolean onurimEnabled;

    @Column(name = "onurim_deleted", nullable = false, columnDefinition = "TINYINT(1) DEFAULT 0")
    private boolean onurimDeleted;

    @Column(name = "vendor_available", nullable = false, columnDefinition = "TINYINT(1) DEFAULT 1")
    private boolean vendorAvailable;

    @Column(nullable = false, columnDefinition = "TINYINT(1) DEFAULT 0")
    private boolean sellable;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @Version
    @Column(nullable = false, columnDefinition = "BIGINT DEFAULT 0")
    private Long version;

    protected ShopBrandSaleSettingJpaEntity() {}

    static ShopBrandSaleSettingJpaEntity from(BrandSaleSetting s) {
        ShopBrandSaleSettingJpaEntity e = new ShopBrandSaleSettingJpaEntity();
        e.id = s.getId();
        e.brandId = s.getBrandId();
        e.onurimProductId = s.getOnurimProductId();
        e.vendorCompanyId = s.getVendorCompanyId();
        e.salePrice = s.getSalePrice();
        e.displayYn = s.isDisplayYn();
        e.vendorName = s.getVendorName();
        e.name = s.getName();
        e.category = s.getCategory();
        e.sortOrder = s.getSortOrder();
        e.memo = s.getMemo();
        e.onurimPrice = s.getOnurimPrice();
        e.onurimEnabled = s.isOnurimEnabled();
        e.onurimDeleted = s.isOnurimDeleted();
        e.vendorAvailable = s.isVendorAvailable();
        e.sellable = s.isSellable();
        e.lastSyncedAt = s.getLastSyncedAt();
        e.version = s.getVersion();
        return e;
    }

    BrandSaleSetting toDomain() {
        return BrandSaleSetting.of(id, brandId, onurimProductId, vendorCompanyId, salePrice, displayYn,
            vendorName, name, category, sortOrder, memo, onurimPrice, onurimEnabled, onurimDeleted,
            vendorAvailable, sellable, lastSyncedAt, version);
    }
}

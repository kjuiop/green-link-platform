package com.greenlink.shopcore.domain.salesetting.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Objects;

/**
 * 온우림 상품 하나에 대한 브랜드별 판매 설정. 판매금액·노출 여부는 운영자가 정하고,
 * 나머지(스냅샷)는 온우림 동기화가 갱신한다.
 */
public class BrandSaleSetting {

    /** 고객 화면 상품 순서: 종류(없으면 뒤) → 정렬 순서 → id. */
    public static final Comparator<BrandSaleSetting> CUSTOMER_ORDER = Comparator
        .comparing((BrandSaleSetting s) -> s.getCategory() == null ? 1 : 0)
        .thenComparing(s -> s.getCategory() == null ? "" : s.getCategory())
        .thenComparingInt(BrandSaleSetting::getSortOrder)
        .thenComparing(BrandSaleSetting::getId);

    private Long id;
    /** 낙관적 락 버전. 읽은 시점 값을 저장 시 그대로 돌려줘 동시 수정을 감지한다. */
    private Long version;
    private Long brandId;
    private Long onurimProductId;
    private Long vendorCompanyId;

    private Long salePrice;
    private boolean displayYn;

    private String vendorName;
    private String name;
    private String category;
    private int sortOrder;
    private String memo;
    private long onurimPrice;
    private boolean onurimEnabled;
    private boolean onurimDeleted;
    private boolean vendorAvailable;
    private boolean sellable;
    private LocalDateTime lastSyncedAt;

    private BrandSaleSetting() {}

    public static BrandSaleSetting create(Long brandId, OnurimProductSnapshot snapshot, LocalDateTime now) {
        BrandSaleSetting s = new BrandSaleSetting();
        s.brandId = brandId;
        s.onurimProductId = snapshot.productId();
        s.copySnapshot(snapshot);
        s.lastSyncedAt = now;
        return s;
    }

    @SuppressWarnings("java:S107")
    public static BrandSaleSetting of(Long id, Long brandId, Long onurimProductId, Long vendorCompanyId,
                                      Long salePrice, boolean displayYn, String vendorName, String name,
                                      String category, int sortOrder, String memo, long onurimPrice,
                                      boolean onurimEnabled, boolean onurimDeleted, boolean vendorAvailable,
                                      boolean sellable, LocalDateTime lastSyncedAt) {
        return of(id, brandId, onurimProductId, vendorCompanyId, salePrice, displayYn, vendorName, name,
            category, sortOrder, memo, onurimPrice, onurimEnabled, onurimDeleted, vendorAvailable, sellable,
            lastSyncedAt, null);
    }

    @SuppressWarnings("java:S107")
    public static BrandSaleSetting of(Long id, Long brandId, Long onurimProductId, Long vendorCompanyId,
                                      Long salePrice, boolean displayYn, String vendorName, String name,
                                      String category, int sortOrder, String memo, long onurimPrice,
                                      boolean onurimEnabled, boolean onurimDeleted, boolean vendorAvailable,
                                      boolean sellable, LocalDateTime lastSyncedAt, Long version) {
        BrandSaleSetting s = new BrandSaleSetting();
        s.version = version;
        s.id = id;
        s.brandId = brandId;
        s.onurimProductId = onurimProductId;
        s.vendorCompanyId = vendorCompanyId;
        s.salePrice = salePrice;
        s.displayYn = displayYn;
        s.vendorName = vendorName;
        s.name = name;
        s.category = category;
        s.sortOrder = sortOrder;
        s.memo = memo;
        s.onurimPrice = onurimPrice;
        s.onurimEnabled = onurimEnabled;
        s.onurimDeleted = onurimDeleted;
        s.vendorAvailable = vendorAvailable;
        s.sellable = sellable;
        s.lastSyncedAt = lastSyncedAt;
        return s;
    }

    /** 스냅샷만 갱신한다. salePrice·displayYn은 건드리지 않는다. 스냅샷 값이 바뀌었으면 true. */
    public boolean applySnapshot(OnurimProductSnapshot snapshot, LocalDateTime now) {
        boolean changed = !Objects.equals(vendorCompanyId, snapshot.vendorCompanyId())
            || !Objects.equals(vendorName, snapshot.vendorName())
            || !Objects.equals(name, snapshot.name())
            || !Objects.equals(category, snapshot.category())
            || sortOrder != snapshot.sortOrder()
            || !Objects.equals(memo, snapshot.memo())
            || onurimPrice != snapshot.price()
            || onurimEnabled != snapshot.enabled()
            || onurimDeleted != snapshot.deleted()
            || vendorAvailable != snapshot.vendorAvailable();
        if (changed) {
            copySnapshot(snapshot);
            lastSyncedAt = now;
        }
        return changed;
    }

    /** 카탈로그 전체를 읽었는데 목록에 없는 경우(삭제된 것으로 취급). */
    public boolean markMissing(LocalDateTime now) {
        if (onurimDeleted && !sellable) {
            return false;
        }
        onurimDeleted = true;
        sellable = false;
        lastSyncedAt = now;
        return true;
    }

    public void changeSale(Long newSalePrice, boolean newDisplayYn) {
        if (newSalePrice != null && newSalePrice <= 0) {
            throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_SALE_PRICE_INVALID);
        }
        if (newDisplayYn && newSalePrice == null) {
            throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_SALE_PRICE_REQUIRED);
        }
        if (newDisplayYn && onurimPrice >= newSalePrice) {
            throw new ShopBusinessException(ShopErrorCode.SALE_SETTING_REVERSE_MARGIN);
        }
        this.salePrice = newSalePrice;
        this.displayYn = newDisplayYn;
    }

    /** 판매금액이 온우림 가격 이하이면 역마진. */
    public boolean isReverseMargin() {
        return salePrice != null && onurimPrice >= salePrice;
    }

    public boolean isExposedToCustomer() {
        return displayYn && sellable && salePrice != null && !isReverseMargin();
    }

    private void copySnapshot(OnurimProductSnapshot s) {
        this.vendorCompanyId = s.vendorCompanyId();
        this.vendorName = s.vendorName();
        this.name = s.name();
        this.category = s.category();
        this.sortOrder = s.sortOrder();
        this.memo = s.memo();
        this.onurimPrice = s.price();
        this.onurimEnabled = s.enabled();
        this.onurimDeleted = s.deleted();
        this.vendorAvailable = s.vendorAvailable();
        this.sellable = !s.deleted() && s.enabled() && s.vendorAvailable();
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public Long getBrandId() { return brandId; }
    public Long getOnurimProductId() { return onurimProductId; }
    public Long getVendorCompanyId() { return vendorCompanyId; }
    public Long getSalePrice() { return salePrice; }
    public boolean isDisplayYn() { return displayYn; }
    public String getVendorName() { return vendorName; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public int getSortOrder() { return sortOrder; }
    public String getMemo() { return memo; }
    public long getOnurimPrice() { return onurimPrice; }
    public boolean isOnurimEnabled() { return onurimEnabled; }
    public boolean isOnurimDeleted() { return onurimDeleted; }
    public boolean isVendorAvailable() { return vendorAvailable; }
    public boolean isSellable() { return sellable; }
    public LocalDateTime getLastSyncedAt() { return lastSyncedAt; }
}

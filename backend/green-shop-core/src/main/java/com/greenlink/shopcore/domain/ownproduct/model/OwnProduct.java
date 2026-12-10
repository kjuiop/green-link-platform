package com.greenlink.shopcore.domain.ownproduct.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 브랜드 자체 상품(#1099, 명세 4.3). 온우림 상품과 별개로 브랜드가 직접 만들어 파는 상품.
 * 주문에는 이름·규격·단가가 스냅샷으로 들어가 이후 바꾸거나 중지해도 지난 주문은 그대로다.
 */
public class OwnProduct {

    public static final int CODE_MAX = 30;
    public static final int NAME_MAX = 100;
    public static final int SPEC_MAX = 50;
    public static final int MEMO_MAX = 500;
    public static final long PRICE_MAX = 100_000_000L;

    private Long id;
    private Long brandId;
    private String code;
    private String name;
    private OwnProductCategory category;
    private String spec;
    private long salePrice;
    private Long cost;
    private String memo;
    private boolean active;
    private int priceBand;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String updatedByName;
    /** 대표 사진 저장 key(#1103). 주문에는 남기지 않는다 — 고를 때 보는 용도 */
    private String photoKey;

    /** 입력값(정리 전). 서비스가 받은 값을 그대로 넘기면 {@link #create}·{@link #update} 가 검증·정리한다 */
    public record Fields(String code, String name, OwnProductCategory category, String spec, Long salePrice,
                         Long cost, String memo) {}

    private OwnProduct() {}

    public static OwnProduct create(Long brandId, Fields fields, String adminName, LocalDateTime now) {
        OwnProduct p = new OwnProduct();
        p.brandId = brandId;
        p.apply(normalize(fields));
        p.active = true;
        p.createdAt = now;
        p.updatedAt = now;
        p.updatedByName = adminName;
        return p;
    }

    /** 바뀐 항목명 목록. 바뀐 게 없으면 빈 목록이고 수정 정보도 그대로 */
    public List<String> update(Fields fields, String adminName, LocalDateTime now) {
        Fields next = normalize(fields);
        List<String> changes = new ArrayList<>();
        diff(changes, "상품코드", code, next.code());
        diff(changes, "상품명", name, next.name());
        diff(changes, "카테고리", category, next.category());
        diff(changes, "규격", spec, next.spec());
        if (salePrice != next.salePrice()) {
            changes.add(String.format("판매가 %,d원→%,d원", salePrice, next.salePrice()));
        }
        diff(changes, "원가", cost, next.cost());
        diff(changes, "메모", memo, next.memo());
        if (!changes.isEmpty()) {
            apply(next);
            touch(adminName, now);
        }
        return changes;
    }

    /** 이미 그 상태면 false(저장·감사 없음) */
    public boolean changeActive(boolean value, String adminName, LocalDateTime now) {
        if (active == value) {
            return false;
        }
        active = value;
        touch(adminName, now);
        return true;
    }

    /** 대표 사진 교체(#1103). 예전 key 를 돌려준다(없으면 null) */
    public String changePhoto(String key, String adminName, LocalDateTime now) {
        if (key == null || key.isBlank()) {
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        }
        String before = photoKey;
        photoKey = key;
        touch(adminName, now);
        return before;
    }

    /** 대표 사진 지우기. 지운 key, 사진이 없었으면 null(변화 없음) */
    public String clearPhoto(String adminName, LocalDateTime now) {
        String before = photoKey;
        if (before == null) {
            return null;
        }
        photoKey = null;
        touch(adminName, now);
        return before;
    }

    /** 가격대(만원 단위): 3만원 미만→3, 3~9만원대→3~9, 10·20·30만원대, 40만원 이상→40 */
    public static int priceBand(long salePrice) {
        long man = salePrice / 10_000;
        if (man < 3) {
            return 3;
        }
        if (man < 10) {
            return (int) man;
        }
        return (int) Math.min(40, man / 10 * 10);
    }

    private void apply(Fields f) {
        code = f.code();
        name = f.name();
        category = f.category();
        spec = f.spec();
        salePrice = f.salePrice();
        cost = f.cost();
        memo = f.memo();
        priceBand = priceBand(salePrice);
    }

    private void touch(String adminName, LocalDateTime now) {
        updatedAt = now;
        updatedByName = adminName;
    }

    private static Fields normalize(Fields f) {
        if (f == null) {
            throw invalid();
        }
        String code = optional(f.code(), CODE_MAX);
        String name = optional(f.name(), NAME_MAX);
        if (name == null || f.category() == null || f.salePrice() == null) {
            throw invalid();
        }
        long price = f.salePrice();
        if (price < 0 || price > PRICE_MAX || (f.cost() != null && (f.cost() < 0 || f.cost() > PRICE_MAX))) {
            throw invalid();
        }
        return new Fields(code, name, f.category(), optional(f.spec(), SPEC_MAX), price, f.cost(),
            optional(f.memo(), MEMO_MAX));
    }

    private static String optional(String raw, int max) {
        if (raw == null) {
            return null;
        }
        String v = raw.strip();
        if (v.length() > max) {
            throw invalid();
        }
        return v.isEmpty() ? null : v;
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_INVALID);
    }

    private static void diff(List<String> out, String label, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            out.add(label);
        }
    }

    @SuppressWarnings("java:S107")
    public static OwnProduct restore(Long id, Long brandId, String code, String name, OwnProductCategory category,
                                     String spec, long salePrice, Long cost, String memo, boolean active,
                                     LocalDateTime createdAt, LocalDateTime updatedAt, String updatedByName) {
        return restore(id, brandId, code, name, category, spec, salePrice, cost, memo, active, createdAt, updatedAt,
            updatedByName, null);
    }

    @SuppressWarnings("java:S107")
    public static OwnProduct restore(Long id, Long brandId, String code, String name, OwnProductCategory category,
                                     String spec, long salePrice, Long cost, String memo, boolean active,
                                     LocalDateTime createdAt, LocalDateTime updatedAt, String updatedByName,
                                     String photoKey) {
        OwnProduct p = new OwnProduct();
        p.photoKey = photoKey;
        p.id = id;
        p.brandId = brandId;
        p.code = code;
        p.name = name;
        p.category = category;
        p.spec = spec;
        p.salePrice = salePrice;
        p.cost = cost;
        p.memo = memo;
        p.active = active;
        p.priceBand = priceBand(salePrice);
        p.createdAt = createdAt;
        p.updatedAt = updatedAt;
        p.updatedByName = updatedByName;
        return p;
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public OwnProductCategory getCategory() { return category; }
    public String getSpec() { return spec; }
    public long getSalePrice() { return salePrice; }
    public Long getCost() { return cost; }
    public String getMemo() { return memo; }
    public boolean isActive() { return active; }
    public int getPriceBand() { return priceBand; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public String getUpdatedByName() { return updatedByName; }
    public String getPhotoKey() { return photoKey; }
}

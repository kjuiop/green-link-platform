package com.greenlink.shopcore.domain.brand.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

public class ShopBrand {

    private static final int NAME_MAX_LENGTH = 100;
    private static final int SLUG_MIN_LENGTH = 3;
    private static final int SLUG_MAX_LENGTH = 50;
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private Long id;
    private Long companyId;
    private String name;
    private String slug;
    private LocalDateTime deletedAt;

    private ShopBrand() {}

    public static ShopBrand create(Long companyId, String name) {
        ShopBrand b = new ShopBrand();
        b.companyId = companyId;
        b.name = normalize(name);
        return b;
    }

    public static ShopBrand of(Long id, Long companyId, String name, LocalDateTime deletedAt) {
        return of(id, companyId, name, null, deletedAt);
    }

    public static ShopBrand of(Long id, Long companyId, String name, String slug, LocalDateTime deletedAt) {
        ShopBrand b = new ShopBrand();
        b.id = id;
        b.companyId = companyId;
        b.name = name;
        b.slug = slug;
        b.deletedAt = deletedAt;
        return b;
    }

    public void rename(String newName) {
        this.name = normalize(newName);
    }

    public void changeSlug(String newSlug) {
        this.slug = normalizeSlug(newSlug);
    }

    public void delete(LocalDateTime now) {
        if (deletedAt == null) {
            this.deletedAt = now;
            this.slug = null;
        }
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public static String normalize(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX_LENGTH) {
            throw new ShopBusinessException(ShopErrorCode.BRAND_NAME_INVALID);
        }
        return trimmed;
    }

    public static String normalizeSlug(String slug) {
        String s = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (s.length() < SLUG_MIN_LENGTH || s.length() > SLUG_MAX_LENGTH || !SLUG_PATTERN.matcher(s).matches()) {
            throw new ShopBusinessException(ShopErrorCode.BRAND_SLUG_INVALID);
        }
        return s;
    }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public String getName() { return name; }
    public String getSlug() { return slug; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
}

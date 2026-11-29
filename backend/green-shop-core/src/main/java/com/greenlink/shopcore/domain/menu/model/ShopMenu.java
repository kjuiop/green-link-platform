package com.greenlink.shopcore.domain.menu.model;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.util.EnumSet;
import java.util.Set;

public class ShopMenu {

    public static final String PROTECTED_URL = "/settings/menus";

    private static final int NAME_MAX = 100;
    private static final int URL_MAX = 200;
    private static final int ICON_MAX = 50;

    private final Long id;
    private final Long parentId;
    private final String name;
    private final String url;
    private final String icon;
    private final int sortOrder;
    private final Set<ShopRole> roles;

    private ShopMenu(Long id, Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.url = url;
        this.icon = icon;
        this.sortOrder = sortOrder;
        this.roles = roles.isEmpty() ? EnumSet.noneOf(ShopRole.class) : EnumSet.copyOf(roles);
    }

    /** 최상위 항목(그룹이 아닌 일반 메뉴)을 만든다. */
    public static ShopMenu create(String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
        return create(null, name, url, icon, sortOrder, roles);
    }

    /** url이 null/blank이면 그룹, 아니면 항목. 입력 규칙을 검증한다. */
    public static ShopMenu create(Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
        String trimmedName = name == null ? "" : name.trim();
        if (trimmedName.isEmpty() || trimmedName.length() > NAME_MAX) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        String normalizedUrl = url == null || url.isBlank() ? null : url.trim();
        String normalizedIcon = icon == null || icon.isBlank() ? null : icon.trim();
        if (normalizedIcon != null && normalizedIcon.length() > ICON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        if (normalizedUrl == null) {
            if (parentId != null) {
                throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
            }
            return new ShopMenu(null, null, trimmedName, null, normalizedIcon, sortOrder, Set.of());
        }
        if (!normalizedUrl.startsWith("/") || normalizedUrl.length() > URL_MAX) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        if (roles == null || roles.isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        return new ShopMenu(null, parentId, trimmedName, normalizedUrl, normalizedIcon, sortOrder, roles);
    }

    /** DB에서 복원한다(검증 없음). */
    public static ShopMenu of(Long id, Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
        return new ShopMenu(id, parentId, name, url, icon, sortOrder, roles);
    }

    /** 내용(이름·url·아이콘·역할)을 바꾼 새 인스턴스. 그룹/항목 종류와 위치는 유지된다. */
    public ShopMenu withContent(String name, String url, String icon, Set<ShopRole> roles) {
        ShopMenu next = create(parentId, name, url, icon, sortOrder, roles);
        if (next.isGroup() != isGroup()) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        return new ShopMenu(id, parentId, next.name, next.url, next.icon, sortOrder, next.roles);
    }

    public ShopMenu withPlacement(Long parentId, int sortOrder) {
        return new ShopMenu(id, parentId, name, url, icon, sortOrder, roles);
    }

    public boolean isGroup() { return url == null; }

    public boolean isProtected() { return PROTECTED_URL.equals(url); }

    public boolean isVisibleTo(ShopRole role) { return roles.contains(role); }

    public Long getId() { return id; }
    public Long getParentId() { return parentId; }
    public String getName() { return name; }
    public String getUrl() { return url; }
    public String getIcon() { return icon; }
    public int getSortOrder() { return sortOrder; }
    public Set<ShopRole> getRoles() { return roles; }
}

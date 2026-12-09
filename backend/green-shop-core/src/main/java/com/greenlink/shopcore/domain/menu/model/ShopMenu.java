package com.greenlink.shopcore.domain.menu.model;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ShopMenu {

    public static final String PROTECTED_URL = "/settings/menus";

    private static final int NAME_MAX = 100;
    private static final int URL_MAX = 200;
    private static final int ICON_MAX = 50;
    public static final int API_PATTERNS_MAX = 20;

    private final Long id;
    private final Long parentId;
    private final String name;
    private final String url;
    private final String icon;
    private final int sortOrder;
    private final Set<ShopRole> roles;
    /** 이 메뉴가 쓰는 API 경로 패턴 — 역할에 메뉴가 없으면 서버가 거절한다(#1064) */
    private final List<ApiPattern> apiPatterns;

    private ShopMenu(Long id, Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
        this(id, parentId, name, url, icon, sortOrder, roles, List.of());
    }

    private ShopMenu(Long id, Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles,
                     List<ApiPattern> apiPatterns) {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.url = url;
        this.icon = icon;
        this.sortOrder = sortOrder;
        this.roles = roles.isEmpty() ? EnumSet.noneOf(ShopRole.class) : EnumSet.copyOf(roles);
        this.apiPatterns = List.copyOf(apiPatterns);
    }

    /** 최상위 항목(그룹이 아닌 일반 메뉴)을 만든다. */
    public static ShopMenu create(String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
        return create(null, name, url, icon, sortOrder, roles);
    }

    /** url이 null/blank이면 그룹, 아니면 항목. 입력 규칙을 검증한다. */
    public static ShopMenu create(Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
        return create(parentId, name, url, icon, sortOrder, roles, List.of());
    }

    /** API 경로 패턴까지 받아 만든다. 그룹에는 패턴을 둘 수 없다. */
    public static ShopMenu create(Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles,
                                  Collection<String> apiPatterns) {
        ShopMenu base = createBase(parentId, name, url, icon, sortOrder, roles);
        List<ApiPattern> patterns = parsePatterns(apiPatterns);
        if (base.isGroup() && !patterns.isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.MENU_API_PATTERN_INVALID);
        }
        return new ShopMenu(null, base.parentId, base.name, base.url, base.icon, base.sortOrder, base.roles, patterns);
    }

    private static ShopMenu createBase(Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles) {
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

    /** DB에서 패턴까지 복원한다. 잘못 저장된 패턴은 건너뛴다(권한을 넓히지 않도록 매칭에서 빠질 뿐). */
    public static ShopMenu of(Long id, Long parentId, String name, String url, String icon, int sortOrder, Set<ShopRole> roles,
                              Collection<String> apiPatterns) {
        List<ApiPattern> patterns = new ArrayList<>();
        if (apiPatterns != null) {
            for (String raw : apiPatterns) {
                try {
                    patterns.add(ApiPattern.parse(raw));
                } catch (ShopBusinessException ignored) {
                    // 저장 당시 검증을 통과했으므로 정상적으로는 오지 않는다
                }
            }
        }
        patterns.sort(java.util.Comparator.comparing(ApiPattern::toString));
        return new ShopMenu(id, parentId, name, url, icon, sortOrder, roles, patterns);
    }

    /** 내용(이름·url·아이콘·역할)을 바꾼 새 인스턴스. 그룹/항목 종류와 위치는 유지된다. */
    public ShopMenu withContent(String name, String url, String icon, Set<ShopRole> roles) {
        return withContent(name, url, icon, roles, null);
    }

    /** apiPatterns 가 null 이면 기존 패턴을 유지한다. */
    public ShopMenu withContent(String name, String url, String icon, Set<ShopRole> roles, Collection<String> apiPatterns) {
        ShopMenu next = create(parentId, name, url, icon, sortOrder, roles,
            apiPatterns == null ? getApiPatterns() : apiPatterns);
        if (next.isGroup() != isGroup()) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        return new ShopMenu(id, parentId, next.name, next.url, next.icon, sortOrder, next.roles, next.apiPatterns);
    }

    public ShopMenu withPlacement(Long parentId, int sortOrder) {
        return new ShopMenu(id, parentId, name, url, icon, sortOrder, roles, apiPatterns);
    }

    public boolean isGroup() { return url == null; }

    public boolean isProtected() { return PROTECTED_URL.equals(url); }

    public boolean isVisibleTo(ShopRole role) { return roles.contains(role); }

    public boolean matchesApi(String method, String uri) {
        return apiPatterns.stream().anyMatch(p -> p.matches(method, uri));
    }

    /** 정규화된 패턴 문자열("GET /api/..."). */
    public List<String> getApiPatterns() { return apiPatterns.stream().map(ApiPattern::toString).toList(); }

    private static List<ApiPattern> parsePatterns(Collection<String> raws) {
        if (raws == null) {
            return List.of();
        }
        Set<String> seen = new LinkedHashSet<>();
        List<ApiPattern> result = new ArrayList<>();
        for (String raw : raws) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            ApiPattern p = ApiPattern.parse(raw);
            if (seen.add(p.toString())) {
                result.add(p);
            }
        }
        if (result.size() > API_PATTERNS_MAX) {
            throw new ShopBusinessException(ShopErrorCode.MENU_API_PATTERN_INVALID);
        }
        return result;
    }

    public Long getId() { return id; }
    public Long getParentId() { return parentId; }
    public String getName() { return name; }
    public String getUrl() { return url; }
    public String getIcon() { return icon; }
    public int getSortOrder() { return sortOrder; }
    public Set<ShopRole> getRoles() { return roles; }
}

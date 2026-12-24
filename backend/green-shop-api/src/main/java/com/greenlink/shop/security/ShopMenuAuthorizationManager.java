package com.greenlink.shop.security;

import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.menu.model.ApiPattern;
import com.greenlink.shopcore.domain.menu.model.MenuApiAccess;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * shop-admin 관리 API 를 메뉴 권한(DB)으로 판단한다(#1064). 권한 변경에 배포가 필요 없다.
 * 1) 관리자 정식 토큰(SCOPE_FULL)만 2) 메뉴와 무관한 공통 API 는 허용 3) 경로에 맞는 메뉴의 역할로 판단
 * 4) 어느 메뉴에도 없는 API 는 사이트 설정(MENU_API_UNMAPPED_MODE)에 따라 허용+로그 또는 거절.
 * 회사·브랜드 데이터 범위는 서비스의 ShopAccessPolicy 가 그대로 확인한다.
 */
@Component
public class ShopMenuAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    static final String MODE_DENY = "DENY";
    private static final long LOG_INTERVAL_MILLIS = 60_000;
    private static final Logger log = LoggerFactory.getLogger(ShopMenuAuthorizationManager.class);

    /** 메뉴와 무관하게 로그인한 관리자 누구나 쓰는 API */
    private static final List<ApiPattern> COMMON = List.of(
        new ApiPattern("GET", "/api/me"),
        new ApiPattern("GET", "/api/menus"),
        new ApiPattern(null, "/api/auth/refresh"),
        new ApiPattern(null, "/api/access-requests/**"),
        new ApiPattern(null, "/api/access-requests"),
        // 화면마다 쓰는 브랜드 선택 목록 — 역할 범위로 이미 걸러서 준다
        new ApiPattern("GET", "/api/brands"));

    private final MenuApiAccessCache cache;
    private final SiteSettingQuery siteSettings;
    private final Map<String, Long> unmappedLoggedAt = new ConcurrentHashMap<>();

    public ShopMenuAuthorizationManager(MenuApiAccessCache cache, SiteSettingQuery siteSettings) {
        this.cache = cache;
        this.siteSettings = siteSettings;
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
                                         RequestAuthorizationContext context) {
        Authentication auth = authentication.get();
        if (auth == null || !auth.isAuthenticated() || !hasAuthority(auth, "SCOPE_FULL")
            || !(auth.getPrincipal() instanceof ShopPrincipal principal)) {
            return new AuthorizationDecision(false);
        }
        HttpServletRequest request = context.getRequest();
        String method = request.getMethod();
        String uri = pathOf(request);
        if (COMMON.stream().anyMatch(p -> p.matches(method, uri))) {
            return new AuthorizationDecision(true);
        }
        return switch (MenuApiAccess.decide(cache.menus(), principal.role(), method, uri)) {
            case ALLOW -> new AuthorizationDecision(true);
            case DENY -> new AuthorizationDecision(false);
            case UNMAPPED -> new AuthorizationDecision(allowUnmapped(principal, method, uri));
        };
    }

    private boolean allowUnmapped(ShopPrincipal principal, String method, String uri) {
        boolean deny = siteSettings.value(SiteSettingKey.MENU_API_UNMAPPED_MODE)
            .map(v -> MODE_DENY.equalsIgnoreCase(v.trim())).orElse(false);
        String key = method + " " + uri.replaceAll("/\\d+(?=/|$)", "/{id}");
        long now = System.currentTimeMillis();
        Long last = unmappedLoggedAt.get(key);
        if (last == null || now - last > LOG_INTERVAL_MILLIS) {
            unmappedLoggedAt.put(key, now);
            log.warn("menu-authz unmapped {} role={} mode={}", key, principal.role(), deny ? "DENY" : "ALLOW_LOG");
        }
        return !deny;
    }

    private static String pathOf(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        return ctx != null && !ctx.isEmpty() && uri.startsWith(ctx) ? uri.substring(ctx.length()) : uri;
    }

    private static boolean hasAuthority(Authentication auth, String authority) {
        for (GrantedAuthority a : auth.getAuthorities()) {
            if (authority.equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }
}

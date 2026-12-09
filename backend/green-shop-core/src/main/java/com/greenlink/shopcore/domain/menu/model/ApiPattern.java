package com.greenlink.shopcore.domain.menu.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.util.AntPathMatcher;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 메뉴가 쓰는 API 경로 패턴. "[METHOD ]/api/path" 형식이며 METHOD 를 생략하면 모든 메서드.
 * 경로는 AntPath: '*' 는 한 칸, '**' 는 여러 칸 (#1064)
 */
public record ApiPattern(String method, String path) {

    public static final int MAX_LENGTH = 200;
    private static final Set<String> METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE");
    private static final Pattern PATH_CHARS = Pattern.compile("^/api/[A-Za-z0-9/_.*{}-]*$");
    /** 공개·회원·인증 API 는 메뉴 권한 대상이 아니다 */
    private static final Set<String> FORBIDDEN_PREFIXES = Set.of("/api/auth", "/api/shop/");
    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    public static ApiPattern parse(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty() || s.length() > MAX_LENGTH) {
            throw invalid();
        }
        String[] parts = s.split("\\s+");
        String method = null;
        String path;
        if (parts.length == 2) {
            method = parts[0].toUpperCase(Locale.ROOT);
            path = parts[1];
            if (!METHODS.contains(method)) {
                throw invalid();
            }
        } else if (parts.length == 1) {
            path = parts[0];
        } else {
            throw invalid();
        }
        if (!PATH_CHARS.matcher(path).matches() || path.contains("//")) {
            throw invalid();
        }
        for (String prefix : FORBIDDEN_PREFIXES) {
            if (path.startsWith(prefix)) {
                throw invalid();
            }
        }
        return new ApiPattern(method, path);
    }

    public boolean matches(String requestMethod, String uri) {
        if (method != null && !method.equalsIgnoreCase(requestMethod)) {
            return false;
        }
        return MATCHER.match(path, uri);
    }

    @Override
    public String toString() {
        return method == null ? path : method + " " + path;
    }

    private static ShopBusinessException invalid() {
        return new ShopBusinessException(ShopErrorCode.MENU_API_PATTERN_INVALID);
    }
}

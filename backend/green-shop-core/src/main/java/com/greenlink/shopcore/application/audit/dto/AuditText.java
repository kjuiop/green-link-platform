package com.greenlink.shopcore.application.audit.dto;

import com.greenlink.shopcore.domain.auth.ShopRole;

import java.util.Collection;
import java.util.stream.Collectors;

/** 감사 로그 요약 문구 도우미. */
public final class AuditText {

    private AuditText() {}

    public static String role(ShopRole role) {
        if (role == null) {
            return "-";
        }
        return switch (role) {
            case SUPER_ADMIN -> "슈퍼관리자";
            case PARTNER_ADMIN -> "파트너관리자";
            case BRAND_ADMIN -> "브랜드관리자";
        };
    }

    public static String ids(Collection<Long> ids) {
        return ids == null || ids.isEmpty() ? "없음"
            : ids.stream().sorted().map(String::valueOf).collect(Collectors.joining(", ", "[", "]"));
    }

    /** 자유 입력(메모 등)은 앞부분만 */
    public static String clip(String text, int max) {
        if (text == null || text.isBlank()) {
            return "(비움)";
        }
        String t = text.strip().replaceAll("\\s+", " ");
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }
}

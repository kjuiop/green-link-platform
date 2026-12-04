package com.greenlink.shopcore.application.ai.dto;

public enum EventKind {
    FUNERAL, WEDDING, OTHER;

    public static EventKind parse(String value) {
        if (value == null) {
            return OTHER;
        }
        try {
            return valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return OTHER;
        }
    }

    private static final java.util.regex.Pattern WEDDING_VENUE =
        java.util.regex.Pattern.compile("예식장|웨딩|컨벤션|채플");
    private static final java.util.regex.Pattern FUNERAL_VENUE =
        java.util.regex.Pattern.compile("장례식장|장례문화원|장례원|추모관");

    /** 장소 이름으로 행사 종류를 추정한다(예식장 → 결혼식, 장례식장 → 장례). 알 수 없으면 OTHER. */
    public static EventKind fromVenue(String venueName) {
        if (venueName == null || venueName.isBlank()) {
            return OTHER;
        }
        if (FUNERAL_VENUE.matcher(venueName).find()) {
            return FUNERAL;
        }
        return WEDDING_VENUE.matcher(venueName).find() ? WEDDING : OTHER;
    }
}

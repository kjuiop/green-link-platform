package com.greenlink.shopcore.application.customerauth.service;

import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Locale;
import java.util.regex.Pattern;

/** 카카오 값 → 회원 값. 알 수 없는 형식은 버린다(null). */
final class KakaoUserMapper {

    private static final Pattern MOBILE = Pattern.compile("^01\\d{8,9}$");
    private static final Pattern AGE = Pattern.compile("^(\\d+)~\\d+$");
    private static final Pattern MMDD = Pattern.compile("^\\d{4}$");
    private static final Pattern YEAR = Pattern.compile("^\\d{4}$");

    private KakaoUserMapper() {}

    /** "+82 10-1234-5678" → "01012345678". 국내 휴대폰이 아니면 null. */
    static String phone(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        if (raw.strip().startsWith("+82")) {
            digits = "0" + digits.substring(2);
        }
        return MOBILE.matcher(digits).matches() ? digits : null;
    }

    static MemberProfile profile(KakaoUser user, LocalDate today) {
        return new MemberProfile(gender(user.gender()), ageRange(user.ageRange()), birthday(user.birthday()),
            birthyear(user.birthyear(), today));
    }

    static boolean hasAny(MemberProfile p) {
        return p.gender() != null || p.ageRange() != null || p.birthday() != null || p.birthyear() != null;
    }

    static String gender(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.strip().toLowerCase(Locale.ROOT)) {
            case "female" -> "FEMALE";
            case "male" -> "MALE";
            default -> null;
        };
    }

    /** "30~39" → "30대", 70 이상 → "70대 이상", 10 미만은 버림 */
    static String ageRange(String raw) {
        if (raw == null) {
            return null;
        }
        var m = AGE.matcher(raw.strip());
        if (!m.matches()) {
            return null;
        }
        int from = Integer.parseInt(m.group(1));
        if (from < 10) {
            return null;
        }
        return from >= 70 ? "70대 이상" : (from / 10 * 10) + "대";
    }

    static String birthday(String raw) {
        if (raw == null || !MMDD.matcher(raw.strip()).matches()) {
            return null;
        }
        String v = raw.strip();
        try {
            MonthDay.of(Integer.parseInt(v.substring(0, 2)), Integer.parseInt(v.substring(2)));
            return v;
        } catch (DateTimeException e) {
            return null;
        }
    }

    /** 만 14세 이상 범위만 */
    static String birthyear(String raw, LocalDate today) {
        if (raw == null || !YEAR.matcher(raw.strip()).matches()) {
            return null;
        }
        int y = Integer.parseInt(raw.strip());
        return y >= 1900 && y <= today.getYear() - CustomerAuthService.MIN_AGE ? raw.strip() : null;
    }
}

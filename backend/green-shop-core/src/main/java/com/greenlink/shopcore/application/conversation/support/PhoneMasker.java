package com.greenlink.shopcore.application.conversation.support;

import java.util.regex.Pattern;

/** 대화 기록의 휴대폰 번호를 가린다: 010-1234-5678 → 010-****-5678. 금액·날짜 같은 다른 숫자는 그대로 둔다. */
public final class PhoneMasker {

    private static final Pattern MOBILE = Pattern.compile("(?<!\\d)(01[016789])[-\\s.]?(\\d{3,4})[-\\s.]?(\\d{4})(?!\\d)");

    private PhoneMasker() {}

    public static String mask(String text) {
        return text == null ? null : MOBILE.matcher(text).replaceAll("$1-****-$3");
    }
}

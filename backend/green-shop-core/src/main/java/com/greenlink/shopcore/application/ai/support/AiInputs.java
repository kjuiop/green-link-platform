package com.greenlink.shopcore.application.ai.support;

import java.util.regex.Pattern;

/** AI 에 넘기는 고객 입력 정리: 제어문자와 message·page·known 태그(프롬프트 경계 흉내)를 없앤다. */
public final class AiInputs {

    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\\n\\r\\t]]");
    private static final Pattern BOUNDARY_TAG = Pattern.compile("(?i)</?\\s*(message|page|known)\\s*>");

    private AiInputs() {
    }

    public static String clean(String value) {
        if (value == null) {
            return "";
        }
        String current = CONTROL_CHARS.matcher(value).replaceAll("");
        String stripped = BOUNDARY_TAG.matcher(current).replaceAll("");
        while (!stripped.equals(current)) {
            current = stripped;
            stripped = BOUNDARY_TAG.matcher(current).replaceAll("");
        }
        return stripped.trim();
    }
}

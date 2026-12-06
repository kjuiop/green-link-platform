package com.greenlink.shopcore.application.ai.service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 붙여넣은 문구에서 첫 링크를 찾는다. 허용 여부(https·내부 주소 등)는 가져오는 쪽에서 판단한다. */
final class LinkExtractor {

    private static final Pattern URL = Pattern.compile("(?i)\\bhttps?://[^\\s<>\"'`]+");
    private static final String TRAILING = ".,;:!?)]}>…·\"'";
    private static final int MAX_URL_LENGTH = 1000;

    private LinkExtractor() {
    }

    static Optional<String> first(String text) {
        Matcher m = URL.matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }
        String url = m.group();
        int end = url.length();
        while (end > 0 && TRAILING.indexOf(url.charAt(end - 1)) >= 0) {
            end--;
        }
        url = url.substring(0, end);
        return url.length() > MAX_URL_LENGTH ? Optional.empty() : Optional.of(url);
    }
}

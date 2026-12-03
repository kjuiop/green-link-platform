package com.greenlink.shop.adapter.out.link;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 에 넘길 페이지 글을 추린다: 제목·설명 메타 → 보이는 본문 → script 안 데이터의 한글 문자열 값.
 * JS 로 화면을 그리는 청첩장은 정보가 script 데이터에만 있어서 그 값도 포함한다. 전체 상한 MAX_LENGTH.
 */
final class PageTextExtractor {

    static final int MAX_LENGTH = 8000;
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    /** "..." 로 감싼 문자열 값 중 한글이나 날짜·시각이 든 것. 키·CSS·토큰 같은 값은 버린다. */
    private static final Pattern QUOTED = Pattern.compile("\"((?:[^\"\\\\]|\\\\.){2,300})\"");
    private static final Pattern USEFUL = Pattern.compile("[가-힣]|\\d{4}-\\d{2}-\\d{2}|\\d{1,2}:\\d{2}");
    private static final Pattern UNICODE_ESCAPE = Pattern.compile("\\\\u([0-9a-fA-F]{4})");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\d[\\d.\\-]{8,}\\d");

    private PageTextExtractor() {
    }

    static String extract(Document doc) {
        StringBuilder out = new StringBuilder();
        Set<String> seen = new LinkedHashSet<>();
        append(out, seen, doc.title());
        for (Element meta : doc.select("meta[property=og:title], meta[property=og:description], meta[name=description], "
            + "meta[name=og:title], meta[name=og:description]")) {
            append(out, seen, meta.attr("content"));
        }

        Document copy = doc.clone();
        copy.select("script, style, noscript, template, svg, iframe").remove();
        append(out, seen, copy.body() == null ? "" : copy.body().text());

        for (Element script : doc.select("script:not([src])")) {
            Matcher m = QUOTED.matcher(script.data());
            while (m.find() && out.length() < MAX_LENGTH) {
                String value = unescape(m.group(1));
                if (USEFUL.matcher(value).find()) {
                    append(out, seen, value);
                }
            }
        }
        String text = maskNumbers(out.toString());
        return text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text;
    }

    /**
     * 계좌번호·전화번호처럼 숫자가 10자리 이상 이어진 값(하이픈·점 허용)을 지운다. 화환 주문에 필요 없는 제3자 개인 정보를
     * 외부 AI 로 보내지 않기 위해서다. 날짜(2026-12-05, 8자리)·시각은 남는다.
     */
    static String maskNumbers(String text) {
        Matcher m = LONG_NUMBER.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            long digits = m.group().chars().filter(Character::isDigit).count();
            m.appendReplacement(sb, digits >= 10 ? "[번호]" : Matcher.quoteReplacement(m.group()));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static void append(StringBuilder out, Set<String> seen, String raw) {
        if (raw == null || out.length() >= MAX_LENGTH) {
            return;
        }
        String value = WHITESPACE.matcher(raw).replaceAll(" ").trim();
        if (value.isEmpty() || !seen.add(value)) {
            return;
        }
        if (!out.isEmpty()) {
            out.append('\n');
        }
        out.append(value);
    }

    static String unescape(String value) {
        Matcher m = UNICODE_ESCAPE.matcher(value);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1), 16))));
        }
        m.appendTail(sb);
        return sb.toString().replace("\\n", " ").replace("\\/", "/").replace("\\\"", "\"");
    }
}

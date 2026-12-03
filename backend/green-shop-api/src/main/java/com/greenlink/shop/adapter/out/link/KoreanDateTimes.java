package com.greenlink.shop.adapter.out.link;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 부고·청첩장에 쓰는 한국어 날짜·시각을 yyyy-MM-ddTHH:mm 으로 바꾼다. 읽지 못하면 빈 문자열.
 * 예: "2026년 12월 5일 토요일 오후 3시", "2026년 12월 03일 09시 00분", "2026.12.05 (토) 13:30".
 * 연도가 없는 날짜는 받지 않는다(추정하지 않는다).
 */
final class KoreanDateTimes {

    private static final Pattern DATE = Pattern.compile("(\\d{4})\\s*(?:년|[.\\-/])\\s*(\\d{1,2})\\s*(?:월|[.\\-/])\\s*(\\d{1,2})\\s*일?");
    private static final Pattern KOREAN_TIME = Pattern.compile("(오전|오후|낮|저녁|밤)?\\s*(\\d{1,2})\\s*시\\s*(?:(\\d{1,2})\\s*분|(반))?");
    private static final Pattern COLON_TIME = Pattern.compile("(오전|오후|낮|저녁|밤)?\\s*(\\d{1,2}):(\\d{2})");

    private KoreanDateTimes() {
    }

    static String parse(String text) {
        if (text == null) {
            return "";
        }
        Matcher d = DATE.matcher(text);
        if (!d.find()) {
            return "";
        }
        String rest = text.substring(d.end());
        int hour;
        int minute;
        Matcher k = KOREAN_TIME.matcher(rest);
        Matcher c = COLON_TIME.matcher(rest);
        boolean hasKorean = k.find();
        boolean hasColon = c.find();
        // 날짜 바로 뒤에 먼저 나오는 시각을 쓴다(뒤쪽의 문의 시간 등은 무시).
        if (hasColon && (!hasKorean || c.start() < k.start())) {
            hour = to24(c.group(1), Integer.parseInt(c.group(2)));
            minute = Integer.parseInt(c.group(3));
        } else if (hasKorean) {
            hour = to24(k.group(1), Integer.parseInt(k.group(2)));
            minute = k.group(3) != null ? Integer.parseInt(k.group(3)) : k.group(4) != null ? 30 : 0;
        } else {
            return "";
        }
        try {
            return LocalDateTime.of(Integer.parseInt(d.group(1)), Integer.parseInt(d.group(2)), Integer.parseInt(d.group(3)),
                hour, minute).toString();
        } catch (DateTimeException e) {
            return "";
        }
    }

    /** 날짜("2026-12-05")와 시각("13:00")이 따로 있는 경우. */
    static String combine(String date, String time) {
        return parse((date == null ? "" : date) + " " + (time == null ? "" : time));
    }

    private static int to24(String meridiem, int hour) {
        if (meridiem == null || meridiem.equals("오전")) {
            return meridiem != null && hour == 12 ? 0 : hour;
        }
        return hour < 12 ? hour + 12 : hour;
    }
}

package com.greenlink.shopcore.application.ai.support;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 부고·청첩장에 쓰는 한국어 날짜·시각을 yyyy-MM-ddTHH:mm 으로 바꾼다. 읽지 못하면 빈 문자열.
 * 예: "2026년 12월 5일 토요일 오후 3시", "2026년 12월 03일 09시 00분", "2026.12.05 (토) 13:30".
 * {@link #parse(String)} 는 연도가 없는 날짜를 받지 않는다(페이지 파서용).
 * {@link #parse(String, LocalDate)} 는 "12월 7일 오전 7시" 처럼 연도가 빠진 문자 문구에 한해 오늘 기준 가장 가까운 앞날로 연도를 채운다.
 */
public final class KoreanDateTimes {

    private static final Pattern DATE = Pattern.compile("(\\d{4})\\s*(?:년|[.\\-/])\\s*(\\d{1,2})\\s*(?:월|[.\\-/])\\s*(\\d{1,2})\\s*일?");
    private static final Pattern MONTH_DAY = Pattern.compile("(\\d{1,2})\\s*월\\s*(\\d{1,2})\\s*일");
    private static final Pattern KOREAN_TIME = Pattern.compile("(오전|오후|낮|저녁|밤)?\\s*(\\d{1,2})\\s*시\\s*(?:(\\d{1,2})\\s*분|(반))?");
    private static final Pattern COLON_TIME = Pattern.compile("(오전|오후|낮|저녁|밤)?\\s*(\\d{1,2}):(\\d{2})");

    private KoreanDateTimes() {
    }

    public static String parse(String text) {
        if (text == null) {
            return "";
        }
        Matcher d = DATE.matcher(text);
        if (!d.find()) {
            return "";
        }
        return at(Integer.parseInt(d.group(1)), Integer.parseInt(d.group(2)), Integer.parseInt(d.group(3)),
            text.substring(d.end()));
    }

    /** 연도가 있으면 {@link #parse(String)} 와 같다. 없으면 today 의 해(이미 지난 날짜면 다음 해)로 채운다. */
    public static String parse(String text, LocalDate today) {
        String withYear = parse(text);
        if (!withYear.isEmpty() || text == null || DATE.matcher(text).find()) {
            return withYear;
        }
        Matcher m = MONTH_DAY.matcher(text);
        if (!m.find()) {
            return "";
        }
        int month = Integer.parseInt(m.group(1));
        int day = Integer.parseInt(m.group(2));
        int year = today.getYear();
        try {
            if (LocalDate.of(year, month, day).isBefore(today.minusDays(1))) {
                year++;
            }
        } catch (DateTimeException e) {
            return "";
        }
        return at(year, month, day, text.substring(m.end()));
    }

    /** 날짜("2026-12-05")와 시각("13:00")이 따로 있는 경우. */
    public static String combine(String date, String time) {
        return parse((date == null ? "" : date) + " " + (time == null ? "" : time));
    }

    private static String at(int year, int month, int day, String rest) {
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
            return LocalDateTime.of(year, month, day, hour, minute).toString();
        } catch (DateTimeException e) {
            return "";
        }
    }

    private static int to24(String meridiem, int hour) {
        if (meridiem == null || meridiem.equals("오전")) {
            return meridiem != null && hour == 12 ? 0 : hour;
        }
        return hour < 12 ? hour + 12 : hour;
    }
}

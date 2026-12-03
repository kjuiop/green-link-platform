package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.support.KoreanDateTimes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 붙여넣은 부고·청첩 문구를 AI 없이 규칙으로 읽는다(비용 0).
 * 업체 양식 문자는 "빈소: …", "발인: 12월 7일 오전 7시" 처럼 "라벨: 값" 줄로 오므로 라벨 사전으로 채운다.
 * 결과는 AI 결과와 똑같이 AiReadService.normalize(날짜 검증·근거 확인)를 거친다. 부족하면 AI 로 넘긴다.
 */
final class TextEventParser {

    /** 줄 앞 기호(■, -, ▶ 등)와 대괄호를 허용한다. 라벨은 한글·공백 1~10자. */
    private static final Pattern LABELED_LINE =
        Pattern.compile("^[\\s\\-*•·▶▷■□◆◇●○※☞>]*\\[?\\s*([가-힣][가-힣 ]{0,9}?)\\s*\\]?\\s*[:：]\\s*(.+)$");
    private static final Pattern DECEASED = Pattern.compile("故\\s*([가-힣]{2,4})");
    /** "발인일시", "입관 일자", "발인일" 처럼 접미어가 붙은 일정 라벨. */
    private static final Pattern CANDIDATE_LABEL = Pattern.compile("^(입관|발인)(?:일시|일자|일|시간)?$");

    private static final Set<String> HALL_LABELS = Set.of("장례식장", "장례장", "예식장", "식장", "웨딩홀", "장소", "예식장소");
    private static final Set<String> ROOM_LABELS = Set.of("빈소", "홀", "예식홀");
    private static final Set<String> ADDRESS_LABELS = Set.of("주소", "장례식장주소", "예식장주소", "위치");
    private static final Set<String> SCHEDULE_LABELS = Set.of("일시", "예식일시", "예식", "날짜", "예식일", "결혼일시");
    private static final Set<String> TIME_LABELS = Set.of("시간", "예식시간");
    private static final List<String> CANDIDATE_LABELS = List.of("입관", "발인");
    private static final Set<String> DECEASED_LABELS = Set.of("고인", "故");
    private static final Set<String> HOST_LABELS = Set.of("상주", "혼주");

    private static final List<String> FUNERAL_WORDS =
        List.of("부고", "별세", "소천", "영면", "타계", "운명", "빈소", "발인", "입관", "장례", "장지", "상주", "조문", "故", "訃告");
    private static final List<String> WEDDING_WORDS =
        List.of("결혼", "청첩", "예식", "신랑", "신부", "웨딩", "혼주", "혼례", "화촉");
    private static final Pattern DATE_EXPRESSION = Pattern.compile(
        "\\d{1,2}\\s*월\\s*\\d{1,2}\\s*일|\\d{4}\\s*[.\\-/]\\s*\\d{1,2}\\s*[.\\-/]\\s*\\d{1,2}|[월화수목금토일]요일|(?:오전|오후)\\s*\\d{1,2}\\s*[시:]");

    private TextEventParser() {
    }

    /** 경조사 단어나 날짜 표현이 하나라도 있으면 true. 정상 문구를 거르는 쪽이 더 나쁘므로 넓게 본다. */
    static boolean looksLikeEvent(String text) {
        return countWords(text, FUNERAL_WORDS) > 0 || countWords(text, WEDDING_WORDS) > 0
            || DATE_EXPRESSION.matcher(text).find();
    }

    static Optional<EventReading> parse(String text, LocalDate today) {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> lines = new LinkedHashMap<>();
        for (String rawLine : text.split("\\R")) {
            Matcher m = LABELED_LINE.matcher(rawLine);
            if (!m.matches()) {
                continue;
            }
            String label = canonical(m.group(1).replace(" ", ""));
            String value = m.group(2).trim();
            if (!value.isEmpty() && !values.containsKey(label)) {
                values.put(label, value);
                lines.put(label, rawLine.trim());
            }
        }

        Map<String, String> evidence = new LinkedHashMap<>();

        String hallLabel = firstPresent(values, HALL_LABELS);
        String roomLabel = firstPresent(values, ROOM_LABELS);
        String hall = hallLabel == null ? "" : values.get(hallLabel);
        String room = roomLabel == null ? "" : values.get(roomLabel);
        String venue = room.isEmpty() || hall.isEmpty() || hall.contains(room) ? (hall.isEmpty() ? room : hall)
            : hall + " " + room;
        if (!venue.isEmpty()) {
            evidence.put("venueName", lines.get(hallLabel != null ? hallLabel : roomLabel));
        }

        String addressLabel = firstPresent(values, ADDRESS_LABELS);
        String address = addressLabel == null ? "" : values.get(addressLabel);

        String scheduleLabel = firstPresent(values, SCHEDULE_LABELS);
        String timeLabel = firstPresent(values, TIME_LABELS);
        String scheduledAt = "";
        if (scheduleLabel != null) {
            String when = values.get(scheduleLabel) + (timeLabel == null ? "" : " " + values.get(timeLabel));
            scheduledAt = KoreanDateTimes.parse(when, today);
            if (!scheduledAt.isEmpty()) {
                evidence.put("scheduledAt", lines.get(scheduleLabel));
            }
        }

        List<EventReading.Candidate> candidates = new ArrayList<>();
        for (String label : CANDIDATE_LABELS) {
            String value = values.get(label);
            String at = value == null ? "" : KoreanDateTimes.parse(value, today);
            if (!at.isEmpty()) {
                candidates.add(new EventReading.Candidate(label, at, lines.get(label)));
            }
        }
        // AI 와 같은 규칙: 일정이 여럿이면 scheduledAt 을 비우고 후보로만 준다.
        if (!candidates.isEmpty() && !scheduledAt.isEmpty()) {
            candidates.add(0, new EventReading.Candidate(scheduleLabel, scheduledAt, lines.get(scheduleLabel)));
            scheduledAt = "";
            evidence.remove("scheduledAt");
        }

        String target = target(text, values, lines, evidence);
        String hostLabel = firstPresent(values, HOST_LABELS);
        String host = hostLabel == null ? "" : values.get(hostLabel);

        if (venue.isEmpty() && address.isEmpty() && scheduledAt.isEmpty() && candidates.isEmpty() && target.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new EventReading(kind(text), venue, address, scheduledAt, target, host, candidates, evidence));
    }

    private static String target(String text, Map<String, String> values, Map<String, String> lines,
                                 Map<String, String> evidence) {
        String deceasedLabel = firstPresent(values, DECEASED_LABELS);
        if (deceasedLabel != null) {
            String name = stripHonorific(values.get(deceasedLabel).replace("故", "").trim());
            if (!name.isEmpty()) {
                evidence.put("targetName", lines.get(deceasedLabel));
                return "故 " + name;
            }
        }
        Matcher d = DECEASED.matcher(text);
        if (d.find()) {
            String name = stripHonorific(d.group(1));
            if (name.length() >= 2) {
                evidence.put("targetName", d.group());
                return "故 " + name;
            }
        }
        String groom = values.getOrDefault("신랑", "");
        String bride = values.getOrDefault("신부", "");
        if (!groom.isEmpty() || !bride.isEmpty()) {
            evidence.put("targetName", lines.get(!groom.isEmpty() ? "신랑" : "신부"));
            return groom.isEmpty() || bride.isEmpty() ? groom + bride : groom + " ♥ " + bride;
        }
        return "";
    }

    private static String canonical(String label) {
        Matcher m = CANDIDATE_LABEL.matcher(label);
        return m.matches() ? m.group(1) : label;
    }

    /** "홍길동님" → "홍길동" (호칭 '님'은 이름이 아니다). */
    private static String stripHonorific(String name) {
        return name.endsWith("님") ? name.substring(0, name.length() - 1).trim() : name;
    }

    private static String kind(String text) {
        int funeral = countWords(text, FUNERAL_WORDS);
        int wedding = countWords(text, WEDDING_WORDS);
        if (funeral == wedding) {
            return "OTHER";
        }
        return funeral > wedding ? "FUNERAL" : "WEDDING";
    }

    private static int countWords(String text, List<String> words) {
        int count = 0;
        for (String word : words) {
            if (text.contains(word)) {
                count++;
            }
        }
        return count;
    }

    private static String firstPresent(Map<String, String> values, Set<String> labels) {
        for (String label : values.keySet()) {
            if (labels.contains(label)) {
                return label;
            }
        }
        return null;
    }
}

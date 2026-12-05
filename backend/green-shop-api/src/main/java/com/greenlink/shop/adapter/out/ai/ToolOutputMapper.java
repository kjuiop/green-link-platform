package com.greenlink.shop.adapter.out.ai;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.dto.ImageReading;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** LLM 도구 호출 입력(JSON → Map)을 SDK 타입 없이 EventReading 으로 옮긴다. 형식이 틀린 값은 버린다. */
final class ToolOutputMapper {

    private static final Set<String> EVIDENCE_KEYS = Set.of("venueName", "scheduledAt", "targetName");
    private static final int MAX_CANDIDATES_SCANNED = 10;

    private ToolOutputMapper() {}

    static EventReading map(Map<?, ?> input) {
        if (input == null) {
            throw new ShopBusinessException(ShopErrorCode.AI_UNAVAILABLE);
        }
        return new EventReading(
            text(input.get("kind")),
            text(input.get("venueName")),
            text(input.get("address")),
            text(input.get("scheduledAt")),
            text(input.get("targetName")),
            text(input.get("hostName")),
            candidates(input.get("scheduleCandidates")),
            evidence(input.get("evidence")));
    }

    /** 이미지 읽기: 행사 값과 함께 이미지 속 글자를 옮겨 적은 transcript 를 받는다(없으면 빈 글). */
    static ImageReading mapImage(Map<?, ?> input) {
        EventReading reading = map(input);
        String transcript = text(input.get("transcript"));
        return new ImageReading(reading, transcript == null ? "" : transcript);
    }

    private static List<EventReading.Candidate> candidates(Object value) {
        List<EventReading.Candidate> out = new ArrayList<>();
        if (!(value instanceof List<?> list)) {
            return out;
        }
        for (Object item : list.subList(0, Math.min(list.size(), MAX_CANDIDATES_SCANNED))) {
            if (item instanceof Map<?, ?> m) {
                out.add(new EventReading.Candidate(text(m.get("label")), text(m.get("value")), text(m.get("evidence"))));
            }
        }
        return out;
    }

    private static Map<String, String> evidence(Object value) {
        Map<String, String> out = new LinkedHashMap<>();
        if (value instanceof Map<?, ?> m) {
            for (String key : EVIDENCE_KEYS) {
                String v = text(m.get(key));
                if (v != null) {
                    out.put(key, v);
                }
            }
        }
        return out;
    }

    private static String text(Object value) {
        return value instanceof String s ? s : null;
    }
}

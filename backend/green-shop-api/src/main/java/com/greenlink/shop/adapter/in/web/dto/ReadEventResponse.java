package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;

import java.util.List;
import java.util.Map;

/**
 * source: TEXT(붙여넣은 문구) / PARSER(링크, 사이트 전용 파서) / AI(링크, AI 가 페이지를 읽음).
 * failureReason: LINK_UNREADABLE(링크를 읽지 못함 → 문구 붙여넣기·직접 입력 안내),
 * NOT_EVENT(부고·청첩과 무관한 글, AI 미호출) 또는 null.
 */
public record ReadEventResponse(String status, String source, String failureReason, Event event) {

    public record Event(String kind, String venueName, String address, String scheduledAt, String targetName,
                        String hostName, List<String> missingFields, Map<String, String> evidence,
                        List<Candidate> scheduleCandidates) {}

    public record Candidate(String label, String value, String evidence) {}

    public static ReadEventResponse from(EventReadResult r) {
        return new ReadEventResponse(r.status().name(), r.source().name(),
            r.failureReason() == null ? null : r.failureReason().name(),
            new Event(r.kind().name(), r.venueName(), r.address(),
                r.scheduledAt(), r.targetName(), r.hostName(), r.missingFields(), r.evidence(),
                r.scheduleCandidates().stream().map(c -> new Candidate(c.label(), c.value(), c.evidence())).toList()));
    }
}

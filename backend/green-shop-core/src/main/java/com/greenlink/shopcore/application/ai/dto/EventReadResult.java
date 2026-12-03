package com.greenlink.shopcore.application.ai.dto;

import java.util.List;
import java.util.Map;

/**
 * 서버 검증을 통과한 읽기 결과. scheduledAt 은 yyyy-MM-dd'T'HH:mm 또는 빈 문자열.
 * failureReason 은 화면 안내를 달리해야 하는 실패에만 채운다(그 외 null).
 */
public record EventReadResult(
    ReadStatus status,
    EventKind kind,
    String venueName,
    String address,
    String scheduledAt,
    String targetName,
    String hostName,
    List<Candidate> scheduleCandidates,
    Map<String, String> evidence,
    List<String> missingFields,
    ReadSource source,
    ReadFailure failureReason) {

    public record Candidate(String label, String value, String evidence) {}

    public EventReadResult withFailure(ReadFailure reason) {
        return new EventReadResult(status, kind, venueName, address, scheduledAt, targetName, hostName,
            scheduleCandidates, evidence, missingFields, source, reason);
    }
}

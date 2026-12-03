package com.greenlink.shopcore.application.ai.dto;

import java.util.List;
import java.util.Map;

/** 서버 검증을 통과한 읽기 결과. scheduledAt 은 yyyy-MM-dd'T'HH:mm 또는 빈 문자열. */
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
    List<String> missingFields) {

    public record Candidate(String label, String value, String evidence) {}
}

package com.greenlink.shopcore.application.ai.dto;

import java.util.List;
import java.util.Map;

/** LLM이 돌려준 원시 추출값. 서버 검증 전이므로 그대로 신뢰하지 않는다. */
public record EventReading(
    String kind,
    String venueName,
    String address,
    String scheduledAt,
    String targetName,
    String hostName,
    List<Candidate> scheduleCandidates,
    Map<String, String> evidence) {

    public record Candidate(String label, String value, String evidence) {}
}

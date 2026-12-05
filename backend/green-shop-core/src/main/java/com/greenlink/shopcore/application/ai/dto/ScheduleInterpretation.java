package com.greenlink.shopcore.application.ai.dto;

/** LLM 이 돌려준 원시 일시 해석. 서버 검증 전이다. */
public record ScheduleInterpretation(String scheduledAt, String evidence) {
}

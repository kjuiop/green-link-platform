package com.greenlink.shopcore.application.ai.dto;

import java.util.List;

/**
 * 규칙이 못 읽은 대화 답변 한 문장. eventKind 와 knownSchedules("발인: 2026-12-07T07:00" 처럼 라벨: 값)는 SCHEDULE 의 맥락이며 없어도 된다.
 * text 는 고객 원문이라 toString 에 남기지 않는다.
 */
public record InterpretCommand(InterpretKind kind, String text, String eventKind, List<String> knownSchedules) {

    @Override
    public String toString() {
        return "InterpretCommand[kind=" + kind + ", textLength=" + (text == null ? 0 : text.length()) + "]";
    }
}

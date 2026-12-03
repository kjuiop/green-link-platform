package com.greenlink.shopcore.application.ai.dto;

import java.util.List;

/**
 * 서버 검증을 통과한 해석 결과. understood=false 면 화면이 되묻는다.
 * SCHEDULE: scheduledAt(yyyy-MM-dd'T'HH:mm 또는 빈 값), evidence(원문에 있는 근거 또는 빈 값).
 * PREFERENCE: priorities(최대 3), budget(원, 없으면 null), category·choose(없으면 null), next·reset.
 */
public record InterpretResult(InterpretKind kind, boolean understood, String scheduledAt, String evidence,
                              List<String> priorities, Long budget, String category, boolean next, boolean reset,
                              String choose) {

    public static InterpretResult schedule(String scheduledAt, String evidence) {
        return new InterpretResult(InterpretKind.SCHEDULE, !scheduledAt.isEmpty(), scheduledAt, evidence, List.of(),
            null, null, false, false, null);
    }

    public static InterpretResult preference(List<String> priorities, Long budget, String category, boolean next,
                                             boolean reset, String choose) {
        boolean understood = !priorities.isEmpty() || budget != null || category != null || next || reset || choose != null;
        return new InterpretResult(InterpretKind.PREFERENCE, understood, "", "", priorities, budget, category, next,
            reset, choose);
    }
}

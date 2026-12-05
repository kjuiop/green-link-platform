package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.ai.dto.InterpretResult;

import java.util.List;

/**
 * understood=false 면 화면이 되묻는다.
 * SCHEDULE: scheduledAt(yyyy-MM-ddTHH:mm 또는 ""), evidence(원문 근거 또는 "").
 * PREFERENCE: priorities, budget(원, 없으면 null), category·choose(없으면 null), next, reset.
 */
public record InterpretResponse(String kind, boolean understood, String scheduledAt, String evidence,
                                List<String> priorities, Long budget, String category, boolean next, boolean reset,
                                String choose) {

    public static InterpretResponse from(InterpretResult r) {
        return new InterpretResponse(r.kind().name(), r.understood(), r.scheduledAt(), r.evidence(), r.priorities(),
            r.budget(), r.category(), r.next(), r.reset(), r.choose());
    }
}

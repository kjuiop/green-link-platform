package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.ai.dto.InterpretCommand;
import com.greenlink.shopcore.application.ai.dto.InterpretKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** kind: SCHEDULE | PREFERENCE. eventKind·knownSchedules 는 SCHEDULE 의 맥락(선택). */
public record InterpretRequest(@NotNull InterpretKind kind,
                               @NotBlank @Size(max = 300) String text,
                               @Size(max = 20) String eventKind,
                               @Size(max = 4) List<@Size(max = 100) String> knownSchedules) {

    public InterpretCommand toCommand() {
        return new InterpretCommand(kind, text, eventKind, knownSchedules);
    }

    @Override
    public String toString() {
        return "InterpretRequest[kind=" + kind + ", textLength=" + (text == null ? 0 : text.length()) + "]";
    }
}

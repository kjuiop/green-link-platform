package com.greenlink.shopcore.application.ai.usecase;

import com.greenlink.shopcore.application.ai.dto.InterpretCommand;
import com.greenlink.shopcore.application.ai.dto.InterpretResult;

public interface AiInterpretUseCase {

    /** clientKey: IP(모든 요청 한도), userKey: 사용자 키(AI 호출만 한도, null 이면 생략). */
    InterpretResult interpret(String slug, InterpretCommand command, String clientKey, String userKey);
}

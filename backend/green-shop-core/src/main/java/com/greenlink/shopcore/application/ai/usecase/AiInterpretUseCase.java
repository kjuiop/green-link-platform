package com.greenlink.shopcore.application.ai.usecase;

import com.greenlink.shopcore.application.ai.dto.InterpretCommand;
import com.greenlink.shopcore.application.ai.dto.InterpretResult;

public interface AiInterpretUseCase {

    InterpretResult interpret(String slug, InterpretCommand command, String clientKey);
}

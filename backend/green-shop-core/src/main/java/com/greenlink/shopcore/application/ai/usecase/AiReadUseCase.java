package com.greenlink.shopcore.application.ai.usecase;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;

public interface AiReadUseCase {

    EventReadResult readEvent(String slug, String rawText, String clientKey);
}

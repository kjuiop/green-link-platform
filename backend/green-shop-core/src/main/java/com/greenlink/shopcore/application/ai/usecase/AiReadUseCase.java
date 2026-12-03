package com.greenlink.shopcore.application.ai.usecase;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;

public interface AiReadUseCase {

    /** clientKey: IP(모든 요청 한도), userKey: 사용자 키(AI 호출만 한도, null 이면 생략). */
    EventReadResult readEvent(String slug, String rawText, String clientKey, String userKey);
}

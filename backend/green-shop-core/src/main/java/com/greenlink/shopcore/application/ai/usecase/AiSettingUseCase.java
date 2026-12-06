package com.greenlink.shopcore.application.ai.usecase;

import com.greenlink.shopcore.application.ai.dto.AiSettingSummary;
import com.greenlink.shopcore.application.common.ManagementActor;

public interface AiSettingUseCase {

    AiSettingSummary get(ManagementActor actor, Long companyId);

    /** apiKey 가 비어 있으면 기존 설정의 모델·사용 여부만 바꾼다(기존 설정이 없으면 AI_KEY_INVALID). */
    AiSettingSummary put(ManagementActor actor, Long companyId, String apiKey, String model, boolean enabled);

    /** 저장된 키로 Anthropic 에 시험 호출을 하고 결과를 반환한다(설정은 바꾸지 않는다). 키가 없으면 AI_KEY_INVALID. */
    AiSettingSummary verify(ManagementActor actor, Long companyId);

    void delete(ManagementActor actor, Long companyId);
}

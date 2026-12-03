package com.greenlink.shopcore.application.ai.dto;

import java.util.List;

/** LLM 이 돌려준 원시 선호 해석. 서버 검증 전이며 값이 없으면 null. */
public record PreferenceInterpretation(List<String> priorities, Long budget, String category, Boolean next,
                                       Boolean reset, String choose) {
}

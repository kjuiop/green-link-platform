package com.greenlink.shopcore.application.ai.port;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.PreferenceInterpretation;
import com.greenlink.shopcore.application.ai.dto.ScheduleInterpretation;

import java.time.LocalDate;
import java.util.List;

/** 대화 답변 한 문장을 정해진 형식으로 바꾼다. text 는 신뢰하지 않는 데이터다. 실패 시 ShopBusinessException(AI_UNAVAILABLE). */
public interface AiTextInterpreter {

    ScheduleInterpretation schedule(AiCredentials credentials, String text, String eventKind,
                                    List<String> knownSchedules, LocalDate today);

    PreferenceInterpretation preference(AiCredentials credentials, String text);
}

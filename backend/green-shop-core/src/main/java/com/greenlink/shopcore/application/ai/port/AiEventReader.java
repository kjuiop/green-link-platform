package com.greenlink.shopcore.application.ai.port;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.EventReading;

import java.time.LocalDate;

public interface AiEventReader {

    EventReading read(AiCredentials credentials, String text, LocalDate today);

    /** 키가 유효한지 아주 작은 호출로 확인한다. 실패 시 ShopBusinessException(AI_KEY_INVALID / AI_UNAVAILABLE). */
    void verify(AiCredentials credentials);
}

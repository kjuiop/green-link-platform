package com.greenlink.shopcore.application.ai.port;

import com.greenlink.shopcore.application.ai.dto.AiCredentials;
import com.greenlink.shopcore.application.ai.dto.EventReading;

import java.time.LocalDate;

public interface AiEventReader {

    EventReading read(AiCredentials credentials, String text, LocalDate today);

    /** 링크 페이지에서 추린 글(page)을 사용자가 함께 보낸 문구(text)와 같이 읽는다. page 도 신뢰하지 않는 데이터다. */
    EventReading readPage(AiCredentials credentials, String text, String page, LocalDate today);

    /** 키가 유효한지 아주 작은 호출로 확인한다. 실패 시 ShopBusinessException(AI_KEY_INVALID / AI_UNAVAILABLE). */
    void verify(AiCredentials credentials);
}

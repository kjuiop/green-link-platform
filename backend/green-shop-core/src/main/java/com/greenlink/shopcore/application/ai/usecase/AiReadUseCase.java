package com.greenlink.shopcore.application.ai.usecase;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;

public interface AiReadUseCase {

    /** clientKey: IP(모든 요청 한도), userKey: 사용자 키(AI 호출만 한도, null 이면 생략). */
    EventReadResult readEvent(String slug, String rawText, String clientKey, String userKey);

    /** 캡처 이미지(base64, 3MB 이하 JPEG·PNG·WEBP)와 선택 문구(rawText, null 가능)를 읽는다. 이미지는 저장하지 않는다. */
    EventReadResult readEventImage(String slug, String imageBase64, String rawText, String clientKey, String userKey);
}

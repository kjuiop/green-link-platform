package com.greenlink.shopcore.application.ai.port;

/**
 * 사용자별 AI 호출 한도. AI 를 실제로 부르기 직전에만 소모한다(무료 경로는 세지 않음).
 * userKey: 로그인 시 "member:{id}"(추후), 비로그인은 "session:{브라우저 쿠키 uuid}". null 이면 항상 허용(IP 한도만 적용).
 */
public interface AiUsageLimiter {

    boolean tryConsume(String userKey);

    /** 주문 접수 성공 시 그 사용자의 횟수를 비운다. */
    void reset(String userKey);
}

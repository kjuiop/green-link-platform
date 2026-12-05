package com.greenlink.shopcore.application.ai.dto;

/**
 * 캡처 이미지를 읽은 원시 결과. transcript 는 이미지에 보이는 글자를 옮겨 적은 것으로,
 * 근거(evidence) 검증의 기준 글이 된다. 서버 검증 전이므로 그대로 신뢰하지 않는다.
 */
public record ImageReading(EventReading reading, String transcript) {}

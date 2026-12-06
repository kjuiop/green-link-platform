package com.greenlink.shopcore.application.ai.dto;

/**
 * 링크에서 가져온 페이지.
 * text: 제목·설명·본문·페이지 데이터에서 추린 글(AI 입력과 근거 검증에 쓴다).
 * parsed: 사이트 전용 파서가 읽은 값. 지원하지 않는 사이트이거나 파서가 실패하면 null.
 */
public record EventPage(String text, EventReading parsed) {}

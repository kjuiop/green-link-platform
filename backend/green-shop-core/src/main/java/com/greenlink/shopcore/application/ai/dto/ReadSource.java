package com.greenlink.shopcore.application.ai.dto;

/**
 * 결과를 어떻게 읽었는지.
 * TEXT: 붙여넣은 문구를 AI로 / PARSER: 링크를 AI 없이 처리(사이트 전용 파서, 또는 AI 를 부르지 않고 끝난 링크 실패)
 * / AI: 링크 페이지를 AI로 / IMAGE: 캡처 이미지를 AI로.
 */
public enum ReadSource {
    TEXT, PARSER, AI, IMAGE
}

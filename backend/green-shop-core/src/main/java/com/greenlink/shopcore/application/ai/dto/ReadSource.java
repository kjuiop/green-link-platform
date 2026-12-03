package com.greenlink.shopcore.application.ai.dto;

/** 결과를 어떻게 읽었는지. TEXT: 붙여넣은 문구를 AI로, PARSER: 링크 페이지를 사이트 전용 파서로, AI: 링크 페이지를 AI로. */
public enum ReadSource {
    TEXT, PARSER, AI
}

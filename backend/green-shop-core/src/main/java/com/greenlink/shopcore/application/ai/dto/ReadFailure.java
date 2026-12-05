package com.greenlink.shopcore.application.ai.dto;

/**
 * FAILED 의 사유 중 화면이 다르게 안내해야 하는 것.
 * LINK_UNREADABLE: 링크를 가져오지 못했거나 페이지에서 읽을 내용이 없음.
 * NOT_EVENT: 경조사 단어도 날짜도 없는 글이라 AI 를 부르지 않고 돌려보냄.
 */
public enum ReadFailure {
    LINK_UNREADABLE,
    NOT_EVENT
}

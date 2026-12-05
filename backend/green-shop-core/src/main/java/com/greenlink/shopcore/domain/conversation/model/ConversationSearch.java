package com.greenlink.shopcore.domain.conversation.model;

import java.util.List;

/**
 * keyword: 대화 내용·주문번호 부분 일치(없으면 조건 없음).
 * orderNos: null 이면 조건 없음, 있으면 그 주문과 연결된 대화만(빈 목록이면 쓰지 않는다 — 호출 쪽에서 빈 결과 처리).
 * problemsOnly: 읽기 실패·AI 오류가 있는 대화만.
 */
public record ConversationSearch(String keyword, List<String> orderNos, boolean problemsOnly) {}

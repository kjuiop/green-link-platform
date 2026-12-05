package com.greenlink.shopcore.domain.conversation.model;

/**
 * MESSAGE: 화면에 오간 메시지(wreath 가 보냄), READ_EVENT·INTERPRET: 서버가 직접 남긴 요청 원문과 응답,
 * NOTICE_ACK: 고객이 개인정보 안내에 [확인했어요]를 누름(created_at 이 확인 일시, content 는 "[버전] 안내 문구").
 */
public enum ConversationLogKind { MESSAGE, READ_EVENT, INTERPRET, NOTICE_ACK, ORDER }

package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/** 주문 한 건의 주문자 이름·번호(숫자만)와 주문 시각(#1142 추천 목록용) */
public record OrdererRecord(String name, String phone, LocalDateTime orderedAt) {}

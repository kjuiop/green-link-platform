package com.greenlink.shopcore.domain.deposit.model;

/** 고객 선수금 잔액(#1119) = 그 고객 정상 입금의 미배분 합 */
public record PrepaidBalance(Long customerId, long balance) {}

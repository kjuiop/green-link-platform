package com.greenlink.shopcore.domain.deposit.model;

import java.util.List;

/** 고객별 선수금 한 쪽(잔액 큰 순). totalBalance 는 전체 합 */
public record PrepaidPage(List<PrepaidBalance> items, long totalCount, long totalBalance) {}

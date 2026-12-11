package com.greenlink.shopcore.application.deposit.dto;

import java.util.List;

/** 입금 월 목록. totalAmount 는 그 달 정상 입금 합 */
public record DepositListView(List<DepositView> items, long totalCount, long totalAmount) {}

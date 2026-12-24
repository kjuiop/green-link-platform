package com.greenlink.shopcore.domain.deposit.model;

import java.util.List;

/** 입금 목록 한 쪽. totalAmount 는 조건 전체(정상 입금) 합 */
public record ShopDepositPage(List<ShopDeposit> items, long totalCount, long totalAmount) {}

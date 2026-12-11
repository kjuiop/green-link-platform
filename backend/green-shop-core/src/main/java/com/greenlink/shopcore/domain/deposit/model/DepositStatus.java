package com.greenlink.shopcore.domain.deposit.model;

/** 입금 상태(#1113). 취소는 지우지 않고 상태만 바꾼다 — 그 입금의 배분은 모두 무효 */
public enum DepositStatus {
    ACTIVE,
    CANCELLED
}

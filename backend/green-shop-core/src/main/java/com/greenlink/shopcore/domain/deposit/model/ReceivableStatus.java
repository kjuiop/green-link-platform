package com.greenlink.shopcore.domain.deposit.model;

/** 주문 입금 상태(#1113) */
public enum ReceivableStatus {
    /** AI flower(PG 결제) — 미수 계산 대상 아님 */
    PG,
    /** 매출도 배분도 없음(결제 전·취소) */
    NONE,
    UNPAID,
    PARTIAL,
    PAID,
    /** 배분이 매출보다 많음(입금 뒤 취소·감액) — 환불 또는 다른 주문 배분 필요 */
    OVERPAID
}

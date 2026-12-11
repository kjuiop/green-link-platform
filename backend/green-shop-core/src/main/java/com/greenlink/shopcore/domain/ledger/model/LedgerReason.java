package com.greenlink.shopcore.domain.ledger.model;

/** 장부 줄이 생긴 까닭(표시용). 금액은 늘 "있어야 할 금액 − 지금까지 기록 합계" 차액이다. */
public enum LedgerReason {
    /** 매출 첫 기록(접수·결제) */
    RECOGNIZED,
    /** 매출 차감(고객 주문 취소) */
    CANCELLED,
    /** 원가 첫 기록(온우림 발주) */
    DISPATCHED,
    /** 원가 차감(온우림 거절·취소) */
    DISPATCH_VOIDED,
    /** 그 밖의 차액(수정·재발주 금액 변경 등) */
    ADJUSTED;

    static LedgerReason of(LedgerKind kind, long recorded, long expected) {
        if (recorded == 0) {
            return kind == LedgerKind.SALE ? RECOGNIZED : DISPATCHED;
        }
        if (expected == 0) {
            return kind == LedgerKind.SALE ? CANCELLED : DISPATCH_VOIDED;
        }
        return ADJUSTED;
    }
}

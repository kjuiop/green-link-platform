package com.greenlink.shopcore.domain.ledger.model;

/** 장부 기록 종류(#1111). 매출과 원가는 별도 원장(명세 7.1) */
public enum LedgerKind {
    /** 매출 — 고객 판매 금액 */
    SALE,
    /** 원가 — 온우림 발주 금액 */
    COST
}

package com.greenlink.shopcore.domain.order.model;

/** 결제 조건(표시값). 입금 처리 여부와는 무관 — 입금은 장부 단계에서. */
public enum PaymentTerms {
    IMMEDIATE,
    TRANSFER,
    MONTHLY,
    OTHER
}

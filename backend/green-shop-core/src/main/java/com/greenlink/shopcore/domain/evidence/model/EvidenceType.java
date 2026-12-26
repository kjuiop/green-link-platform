package com.greenlink.shopcore.domain.evidence.model;

/** 증빙 종류(#1200). 카드결제는 증빙이 아니라 결제라 따로 다룬다 */
public enum EvidenceType {
    TAX_INVOICE,
    CASH_RECEIPT,
    TRANSACTION_STATEMENT,
    SIMPLE_RECEIPT,
    OTHER
}

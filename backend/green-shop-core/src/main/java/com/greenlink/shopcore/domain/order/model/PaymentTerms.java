package com.greenlink.shopcore.domain.order.model;

/**
 * 결제 조건(표시값). 입금 처리 여부와는 무관 — 입금은 장부 단계에서.
 * 계산서·현금영수증·간이영수증을 골라도 결제 완료로 보지 않는다(#1138).
 */
public enum PaymentTerms {
    /** 계좌이체(통장입금) */
    TRANSFER(true),
    /** 계산서 */
    TAX_INVOICE(true),
    /** 월말거래 */
    MONTHLY(true),
    /** 간이영수증 */
    SIMPLE_RECEIPT(true),
    /** 현금영수증 */
    CASH_RECEIPT(true),
    /** 카드결제(카드 정보는 받지 않는다 — 결제사 연동 때 보안창으로) */
    CARD(true),
    /** #1138 이전 값(즉시결제). 기존 주문 표시용 — 새로 고를 수 없다 */
    IMMEDIATE(false),
    /** #1138 이전 값(기타). 기존 주문 표시용 — 새로 고를 수 없다 */
    OTHER(false);

    private final boolean selectable;

    PaymentTerms(boolean selectable) {
        this.selectable = selectable;
    }

    /** 새로 고를 수 있는 값인지(이전 값은 이미 저장된 그대로만 유지) */
    public boolean selectable() {
        return selectable;
    }
}

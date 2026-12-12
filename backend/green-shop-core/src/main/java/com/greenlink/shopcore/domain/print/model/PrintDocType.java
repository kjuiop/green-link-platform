package com.greenlink.shopcore.domain.print.model;

/** 출력 문서 종류(#1125). 거래명세표·간이영수증(#1129), E-3 에서 리본·카드가 더해진다. 문구 수정·원본 반영은 인수증만. */
public enum PrintDocType {
    /** 인수증 — 금액 기본 숨김(명세 8.1) */
    DELIVERY_RECEIPT("delivery-receipt-v1"),
    /** 거래명세표 — 상품·수량·단가·합계(면세라 세액 분리 없음) */
    TRANSACTION_STATEMENT("transaction-statement-v1"),
    /** 간이영수증 — 확인된 입금만, 전자 증빙 아님 */
    SIMPLE_RECEIPT("simple-receipt-v1");

    private final String templateVersion;

    PrintDocType(String templateVersion) {
        this.templateVersion = templateVersion;
    }

    public String templateVersion() { return templateVersion; }

    /** 출력 중 문구(리본·카드)를 고치고 원본에 반영할 수 있는 문서 */
    public boolean editsTexts() { return this == DELIVERY_RECEIPT; }
}

package com.greenlink.shopcore.domain.print.model;

/** 출력 문서 종류(#1125). 10c 에서 거래명세표·간이영수증, E-3 에서 리본·카드가 더해진다. */
public enum PrintDocType {
    /** 인수증 — 금액 기본 숨김(명세 8.1) */
    DELIVERY_RECEIPT("delivery-receipt-v1");

    private final String templateVersion;

    PrintDocType(String templateVersion) {
        this.templateVersion = templateVersion;
    }

    public String templateVersion() { return templateVersion; }
}

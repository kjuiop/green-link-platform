package com.greenlink.shopcore.domain.customer.model;

/** 현금영수증 구분(#1138). 소득공제는 휴대폰 번호, 지출증빙은 사업자번호로 발급한다 */
public enum CashReceiptType {
    /** 소득공제 */
    INCOME_DEDUCTION,
    /** 지출증빙 */
    EXPENSE_PROOF
}

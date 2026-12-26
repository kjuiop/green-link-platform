package com.greenlink.shopcore.domain.evidence.model;

/** 주문 증빙처리 상태(#1200). 입금(미수)과 별개. 행이 없는 주문은 PENDING */
public enum EvidenceStatus {
    PENDING,
    ISSUED,
    NOT_REQUIRED
}

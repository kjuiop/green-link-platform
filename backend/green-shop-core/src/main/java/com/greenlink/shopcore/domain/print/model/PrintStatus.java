package com.greenlink.shopcore.domain.print.model;

/**
 * 출력 상태(#1125, T-034). 브라우저 인쇄는 실제 완료를 알려 주지 않으므로 사람이 확인한 것만 PRINTED.
 * REQUESTED 로 남은 기록은 화면에서 '확인 필요'.
 */
public enum PrintStatus {
    REQUESTED,
    PRINTED,
    CANCELLED
}

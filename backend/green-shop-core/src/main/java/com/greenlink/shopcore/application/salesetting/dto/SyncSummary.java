package com.greenlink.shopcore.application.salesetting.dto;

/** 배치 한 회차 결과. skipped는 다른 동기화가 진행 중이거나 카탈로그를 읽지 못해 아무것도 하지 않은 경우. */
public record SyncSummary(boolean skipped, int brandCount, int failedBrandCount) {

    public static SyncSummary skippedRun() {
        return new SyncSummary(true, 0, 0);
    }
}

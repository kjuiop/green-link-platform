package com.greenlink.shopcore.domain.order.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * 온우림 진행 상태(마지막으로 확인한 값). status 는 온우림 값 그대로: PENDING·ACCEPTED·DELIVERED·REJECTED·CANCELLED.
 * 아직 한 번도 확인하지 않았으면 {@link #NONE}.
 */
public record OnurimProgress(String status, LocalDateTime acceptedAt, LocalDateTime completedAt, LocalDateTime checkedAt) {

    public static final OnurimProgress NONE = new OnurimProgress(null, null, null, null);
    public static final String PENDING = "PENDING";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String DELIVERED = "DELIVERED";
    public static final String REJECTED = "REJECTED";
    public static final String CANCELLED = "CANCELLED";
    private static final Set<String> FINAL = Set.of(DELIVERED, REJECTED, CANCELLED);

    /** 끝난 상태(배송 완료·거절·취소)는 다시 묻지 않는다. */
    public boolean isFinal() {
        return status != null && FINAL.contains(status);
    }

    public boolean needsRefresh(LocalDateTime now, Duration minInterval) {
        return !isFinal() && (checkedAt == null || !checkedAt.plus(minInterval).isAfter(now));
    }
}

package com.greenlink.shopcore.domain.order.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * 온우림 진행 상태(마지막으로 확인한 값). status 는 온우림 값 그대로: PENDING·ACCEPTED·DELIVERED·REJECTED·CANCELLED.
 * 아직 한 번도 확인하지 않았으면 {@link #NONE}.
 */
public record OnurimProgress(String status, LocalDateTime acceptedAt, LocalDateTime completedAt, LocalDateTime checkedAt,
                             String vendorName) {

    public static final OnurimProgress NONE = new OnurimProgress(null, null, null, null, null);
    public static final String PENDING = "PENDING";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String DELIVERED = "DELIVERED";
    public static final String REJECTED = "REJECTED";
    public static final String CANCELLED = "CANCELLED";
    /** 온우림에서 더 바뀔 수 없는 상태. 수주거절은 수주사를 바꿔 발주대기·수주완료로 되살아날 수 있어 포함하지 않는다(#1070). */
    private static final Set<String> SETTLED = Set.of(DELIVERED, CANCELLED);
    private static final Set<String> OPEN = Set.of(PENDING, ACCEPTED);

    /** 수주사 이름 없이(온우림이 알려주지 않았을 때) */
    public OnurimProgress(String status, LocalDateTime acceptedAt, LocalDateTime completedAt, LocalDateTime checkedAt) {
        this(status, acceptedAt, completedAt, checkedAt, null);
    }

    /** 배송 완료·취소 — 다시 묻지 않는다. */
    public boolean isSettled() {
        return status != null && SETTLED.contains(status);
    }

    /** 진행 중(미확인·발주대기·수주완료). 거절·취소·배송 완료는 아님 — 지연·적립 예정 판단용. */
    public boolean isOpen() {
        return status == null || OPEN.contains(status);
    }

    public boolean needsRefresh(LocalDateTime now, Duration minInterval) {
        return !isSettled() && (checkedAt == null || !checkedAt.plus(minInterval).isAfter(now));
    }
}

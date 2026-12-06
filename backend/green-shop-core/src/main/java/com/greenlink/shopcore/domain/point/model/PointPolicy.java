package com.greenlink.shopcore.domain.point.model;

/** 포인트 정책: 결제 금액의 5% 적립(원 미만 버림), 유효기간 없음. */
public final class PointPolicy {

    public static final int EARN_PERCENT = 5;

    private PointPolicy() {}

    public static long earnFor(long paidAmount) {
        return paidAmount <= 0 ? 0 : paidAmount * EARN_PERCENT / 100;
    }
}

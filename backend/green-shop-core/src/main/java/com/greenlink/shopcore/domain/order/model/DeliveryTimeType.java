package com.greenlink.shopcore.domain.order.model;

/**
 * 배송시간 형식(#1152). 온우림 주문의 배송시간 형식과 같다 — 라벨은 온우림에 그대로 보낸다.
 * hasTime: 시·분을 입력받는 형식. 3시간이내(수주 승인 + 3시간, 온우림 기준)·직접입력은 시각 없이 배송일만.
 */
public enum DeliveryTimeType {
    /** 지정 시각까지 배송(마감) */
    BY("까지", true),
    /** 시각 = 예식 시작 */
    CEREMONY("예식", true),
    /** 시각 = 행사 시작 */
    EVENT("행사", true),
    /** 수주 승인 후 3시간 이내 */
    WITHIN_3H("3시간이내", false),
    /** 직접 입력한 문구 */
    CUSTOM("직접입력", false);

    private final String onurimLabel;
    private final boolean hasTime;

    DeliveryTimeType(String onurimLabel, boolean hasTime) {
        this.onurimLabel = onurimLabel;
        this.hasTime = hasTime;
    }

    public String onurimLabel() {
        return onurimLabel;
    }

    public boolean hasTime() {
        return hasTime;
    }

    /** 시각이 행사 시작 시각인 형식(예식·행사) — 행사 시각으로도 보존한다 */
    public boolean isEventStart() {
        return this == CEREMONY || this == EVENT;
    }

    /** 저장값이 없으면(기존 주문·AI flower) 까지 */
    public static DeliveryTimeType orDefault(DeliveryTimeType type) {
        return type == null ? BY : type;
    }
}

package com.greenlink.shopcore.domain.order.model;

import java.time.LocalDateTime;

/** 결제 완료 후 온우림 발주 진행 상태. 결제 전 주문은 {@link #NONE}. */
public record OnurimHandOff(LocalDateTime paidAt, Long onurimOrderId, String onurimOrderNumber, int attempts,
                            LocalDateTime nextAttemptAt, String failReason) {

    public static final OnurimHandOff NONE = new OnurimHandOff(null, null, null, 0, null, null);
}

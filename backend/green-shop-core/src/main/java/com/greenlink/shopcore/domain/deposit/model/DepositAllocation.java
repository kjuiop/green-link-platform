package com.greenlink.shopcore.domain.deposit.model;

import java.time.LocalDateTime;

/**
 * 입금을 주문에 적용한 금액(#1113). 해제해도 지우지 않고 releasedAt 만 남긴다.
 * 유효 = 입금이 ACTIVE 이고 releasedAt 이 없음.
 */
public record DepositAllocation(Long id, Long depositId, Long orderId, long amount, LocalDateTime createdAt,
                                LocalDateTime releasedAt) {

    public boolean isActive() {
        return releasedAt == null;
    }

    DepositAllocation release(LocalDateTime now) {
        return new DepositAllocation(id, depositId, orderId, amount, createdAt, now);
    }
}

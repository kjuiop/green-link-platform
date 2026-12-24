package com.greenlink.shopcore.domain.deposit.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 입금에서 돌려준 돈의 기록(#1119). 실제 송금은 직원이 따로 하고 결과만 남긴다.
 * 취소해도 지우지 않고 cancelledAt·cancelReason 만 남긴다.
 */
public record DepositRefund(Long id, Long depositId, LocalDate refundedOn, DepositMethod method, long amount,
                            String reason, String createdByName, LocalDateTime createdAt, LocalDateTime cancelledAt,
                            String cancelReason) {

    public boolean isActive() {
        return cancelledAt == null;
    }

    DepositRefund cancel(String reason, LocalDateTime now) {
        return new DepositRefund(id, depositId, refundedOn, method, amount, this.reason, createdByName, createdAt, now,
            reason);
    }
}

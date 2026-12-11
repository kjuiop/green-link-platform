package com.greenlink.shopcore.domain.ledger.model;

import java.time.LocalDateTime;

/**
 * 장부 한 줄(#1111). 쌓기만 하고 고치거나 지우지 않는다 — 지난 달 합계가 바뀌지 않는다.
 * amount 는 부호 있는 금액(+매출·원가 발생, −취소·차감). occurredAt 이 속한 달이 매출월·원가월.
 */
public record LedgerEntry(Long id, Long brandId, Long companyId, Long orderId, Long customerId, LedgerKind kind,
                         long amount, LedgerReason reason, LocalDateTime occurredAt) {
}

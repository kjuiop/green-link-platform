package com.greenlink.shopcore.domain.deposit.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 주문에 걸린 배분 한 건과 그 입금 정보(주문 상세 표시용). active = 입금 정상·해제 안 됨 */
public record OrderAllocation(Long allocationId, Long depositId, LocalDate receivedOn, DepositMethod method,
                              String depositorName, long amount, LocalDateTime createdAt, boolean active) {}

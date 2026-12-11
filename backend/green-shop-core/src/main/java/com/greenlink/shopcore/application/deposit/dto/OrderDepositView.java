package com.greenlink.shopcore.application.deposit.dto;

import com.greenlink.shopcore.domain.deposit.model.OrderAllocation;
import com.greenlink.shopcore.domain.deposit.model.OrderReceivable;
import com.greenlink.shopcore.domain.deposit.model.ReceivableStatus;

import java.util.List;

/** 주문 입금 상태 — 주문 상세 표시용 */
public record OrderDepositView(Long orderId, OrderReceivable receivable, ReceivableStatus status,
                               List<OrderAllocation> allocations) {}

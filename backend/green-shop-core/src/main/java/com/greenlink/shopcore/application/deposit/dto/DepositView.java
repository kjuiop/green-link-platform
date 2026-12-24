package com.greenlink.shopcore.application.deposit.dto;

import com.greenlink.shopcore.domain.deposit.model.DepositAllocation;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;

import java.util.List;

/** 입금 한 건과 고객 이름, 배분(주문번호 포함) */
public record DepositView(ShopDeposit deposit, String customerName, List<Allocation> allocations) {

    public record Allocation(DepositAllocation allocation, String orderNo) {}
}

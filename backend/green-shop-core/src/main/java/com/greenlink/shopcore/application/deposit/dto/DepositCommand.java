package com.greenlink.shopcore.application.deposit.dto;

import com.greenlink.shopcore.domain.deposit.model.DepositMethod;

import java.time.LocalDate;
import java.util.List;

/** 입금 등록. customerId 는 없어도 된다(누가 보냈는지 모를 때). allocations 는 비어도 된다(전액 미배분) */
public record DepositCommand(Long customerId, LocalDate receivedOn, DepositMethod method, long amount,
                             String depositorName, String memo, List<AllocationLine> allocations) {

    public List<AllocationLine> allocationsOrEmpty() {
        return allocations == null ? List.of() : allocations;
    }
}

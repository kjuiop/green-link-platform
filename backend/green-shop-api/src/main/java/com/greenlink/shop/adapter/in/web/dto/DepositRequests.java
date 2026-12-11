package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.deposit.dto.AllocationLine;
import com.greenlink.shopcore.application.deposit.dto.DepositCommand;
import com.greenlink.shopcore.application.deposit.dto.RefundCommand;
import com.greenlink.shopcore.domain.deposit.model.DepositMethod;

import java.time.LocalDate;
import java.util.List;

/** 입금 요청(#1113) */
public final class DepositRequests {

    private DepositRequests() {}

    public record Line(Long orderId, Long amount) {
        AllocationLine toLine() {
            return new AllocationLine(orderId, amount == null ? 0 : amount);
        }
    }

    public record Register(Long customerId, LocalDate receivedOn, DepositMethod method, Long amount,
                           String depositorName, String memo, List<Line> allocations) {
        public DepositCommand toCommand() {
            return new DepositCommand(customerId, receivedOn, method, amount == null ? 0 : amount, depositorName, memo,
                lines(allocations));
        }
    }

    public record Allocate(List<Line> allocations) {
        public List<AllocationLine> toLines() {
            return lines(allocations);
        }
    }

    public record Cancel(String reason) {}

    public record Refund(LocalDate refundedOn, DepositMethod method, Long amount, String reason) {
        public RefundCommand toCommand() {
            return new RefundCommand(refundedOn, method, amount == null ? 0 : amount, reason);
        }
    }

    public record AssignCustomer(Long customerId) {}

    /** amount 가 없으면 min(미수, 선수금) */
    public record UsePrepaid(Long amount) {}

    private static List<AllocationLine> lines(List<Line> in) {
        return in == null ? List.of() : in.stream().map(l -> l == null ? null : l.toLine()).toList();
    }
}

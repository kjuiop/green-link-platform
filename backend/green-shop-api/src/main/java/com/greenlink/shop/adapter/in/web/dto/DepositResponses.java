package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.deposit.dto.CustomerStatementView;
import com.greenlink.shopcore.application.deposit.dto.DepositListView;
import com.greenlink.shopcore.application.deposit.dto.DepositView;
import com.greenlink.shopcore.application.deposit.dto.OrderDepositView;
import com.greenlink.shopcore.application.deposit.dto.PrepaidListView;
import com.greenlink.shopcore.application.deposit.dto.ReceivableListView;
import com.greenlink.shopcore.domain.deposit.model.OrderAllocation;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import com.greenlink.shopcore.domain.order.model.ShopOrder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 입금·미수 응답(#1113) */
public final class DepositResponses {

    private DepositResponses() {}

    public record Allocation(Long id, Long orderId, String orderNo, long amount, LocalDateTime createdAt,
                             LocalDateTime releasedAt, boolean active) {}

    public record Refund(Long id, LocalDate refundedOn, String method, long amount, String reason,
                         String createdByName, LocalDateTime createdAt, LocalDateTime cancelledAt, String cancelReason,
                         boolean active) {}

    public record Deposit(Long id, Long customerId, String customerName, LocalDate receivedOn, String method,
                          long amount, long allocatedAmount, long refundedAmount, long unallocatedAmount,
                          String depositorName, String memo, String createdByName, String status, String cancelReason,
                          LocalDateTime cancelledAt, LocalDateTime createdAt, List<Allocation> allocations,
                          List<Refund> refunds) {
        public static Deposit from(DepositView v) {
            ShopDeposit d = v.deposit();
            return new Deposit(d.getId(), d.getCustomerId(), v.customerName(), d.getReceivedOn(), d.getMethod().name(),
                d.getAmount(), d.allocatedAmount(), d.refundedAmount(), d.unallocatedAmount(), d.getDepositorName(),
                d.getMemo(), d.getCreatedByName(), d.getStatus().name(), d.getCancelReason(), d.getCancelledAt(),
                d.getCreatedAt(),
                v.allocations().stream().map(a -> new Allocation(a.allocation().id(), a.allocation().orderId(),
                    a.orderNo(), a.allocation().amount(), a.allocation().createdAt(), a.allocation().releasedAt(),
                    d.isActive() && a.allocation().isActive())).toList(),
                d.getRefunds().stream().map(r -> new Refund(r.id(), r.refundedOn(), r.method().name(), r.amount(),
                    r.reason(), r.createdByName(), r.createdAt(), r.cancelledAt(), r.cancelReason(),
                    d.isActive() && r.isActive())).toList());
        }
    }

    public record DepositList(List<Deposit> items, long totalCount, long totalAmount) {
        public static DepositList from(DepositListView v) {
            return new DepositList(v.items().stream().map(Deposit::from).toList(), v.totalCount(), v.totalAmount());
        }
    }

    public record Receivable(Long orderId, String orderNo, LocalDateTime createdAt, LocalDateTime deliveryAt,
                             Long customerId, String ordererName, String orderStatus, long sale, long allocated,
                             long outstanding) {}

    public record ReceivableList(List<Receivable> items, long totalCount, long totalOutstanding) {
        public static ReceivableList from(ReceivableListView v) {
            return new ReceivableList(v.items().stream().map(r -> {
                ShopOrder o = r.order();
                return new Receivable(o.getId(), o.getOrderNo(), o.getCreatedAt(), o.getDetails().deliveryAt(),
                    o.getCustomerId(), o.getDetails().ordererName(), o.getOrderStatus().name(), r.receivable().sale(),
                    r.receivable().allocated(), r.receivable().outstanding());
            }).toList(), v.totalCount(), v.totalOutstanding());
        }
    }

    public record OrderAllocationItem(Long allocationId, Long depositId, LocalDate receivedOn, String method,
                                      String depositorName, long amount, LocalDateTime createdAt, boolean active) {
        static OrderAllocationItem from(OrderAllocation a) {
            return new OrderAllocationItem(a.allocationId(), a.depositId(), a.receivedOn(), a.method().name(),
                a.depositorName(), a.amount(), a.createdAt(), a.active());
        }
    }

    public record OrderDeposit(Long orderId, long sale, long allocated, long outstanding, String status,
                               List<OrderAllocationItem> allocations, long prepaidBalance) {
        public static OrderDeposit from(OrderDepositView v) {
            return new OrderDeposit(v.orderId(), v.receivable().sale(), v.receivable().allocated(),
                v.receivable().outstanding(), v.status().name(),
                v.allocations().stream().map(OrderAllocationItem::from).toList(), v.prepaidBalance());
        }
    }

    public record PrepaidRow(Long customerId, String customerName, long balance) {}

    public record PrepaidList(List<PrepaidRow> items, long totalCount, long totalBalance) {
        public static PrepaidList from(PrepaidListView v) {
            return new PrepaidList(v.items().stream().map(r -> new PrepaidRow(r.customerId(), r.customerName(),
                r.balance())).toList(), v.totalCount(), v.totalBalance());
        }
    }

    public record StatementLine(LocalDateTime at, String type, Long refId, String label, String note, long amount,
                                long balance) {}

    public record Statement(Long customerId, String customerName, long saleTotal, long depositTotal, long refundTotal,
                            long balance, long prepaidBalance, List<StatementLine> lines) {
        public static Statement from(CustomerStatementView v) {
            return new Statement(v.customerId(), v.customerName(), v.saleTotal(), v.depositTotal(), v.refundTotal(),
                v.balance(), v.prepaidBalance(),
                v.lines().stream().map(l -> new StatementLine(l.at(), l.type().name(), l.refId(), l.label(), l.note(),
                    l.amount(), l.balance())).toList());
        }
    }
}

package com.greenlink.shopcore.domain.deposit.model;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 입금(#1113). 들어온 돈 한 건 — 여러 주문에 나눠 배분한다. 배분 합은 입금액을 넘지 않고, 남은 돈은 미배분(9c 선수금).
 * 취소·배분 해제는 지우지 않고 상태·해제 시각만 남긴다.
 * 미배분 = 입금액 − 유효 배분 − 유효 환불(#1119). 고객이 있으면 그 고객의 선수금이 된다.
 */
public class ShopDeposit {

    static final long AMOUNT_MAX = 100_000_000L;
    private static final int NAME_MAX = 50;
    private static final int MEMO_MAX = 500;
    private static final int REASON_MAX = 200;

    private Long id;
    private Long brandId;
    private Long companyId;
    private Long customerId;
    private LocalDate receivedOn;
    private DepositMethod method;
    private long amount;
    private String depositorName;
    private String memo;
    private Long createdByAdminId;
    private String createdByName;
    private DepositStatus status;
    private String cancelReason;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
    private List<DepositAllocation> allocations;
    private List<DepositRefund> refunds;

    private ShopDeposit() {}

    public static ShopDeposit register(Long brandId, Long companyId, Long customerId, LocalDate receivedOn,
                                       DepositMethod method, long amount, String depositorName, String memo,
                                       Long adminId, String adminName, LocalDateTime now) {
        if (brandId == null || receivedOn == null || method == null || receivedOn.isAfter(now.toLocalDate())
            || amount <= 0 || amount > AMOUNT_MAX) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_INVALID);
        }
        ShopDeposit d = new ShopDeposit();
        d.brandId = brandId;
        d.companyId = companyId;
        d.customerId = customerId;
        d.receivedOn = receivedOn;
        d.method = method;
        d.amount = amount;
        d.depositorName = optional(depositorName, NAME_MAX);
        d.memo = optional(memo, MEMO_MAX);
        d.createdByAdminId = adminId;
        d.createdByName = adminName == null || adminName.isBlank() ? null : adminName.strip();
        d.status = DepositStatus.ACTIVE;
        d.createdAt = now;
        d.allocations = new ArrayList<>();
        d.refunds = new ArrayList<>();
        return d;
    }

    public static ShopDeposit restore(Long id, Long brandId, Long companyId, Long customerId, LocalDate receivedOn,
                                      DepositMethod method, long amount, String depositorName, String memo,
                                      Long createdByAdminId, String createdByName, DepositStatus status,
                                      String cancelReason, LocalDateTime cancelledAt, LocalDateTime createdAt,
                                      List<DepositAllocation> allocations, List<DepositRefund> refunds) {
        ShopDeposit d = new ShopDeposit();
        d.id = id;
        d.brandId = brandId;
        d.companyId = companyId;
        d.customerId = customerId;
        d.receivedOn = receivedOn;
        d.method = method;
        d.amount = amount;
        d.depositorName = depositorName;
        d.memo = memo;
        d.createdByAdminId = createdByAdminId;
        d.createdByName = createdByName;
        d.status = status;
        d.cancelReason = cancelReason;
        d.cancelledAt = cancelledAt;
        d.createdAt = createdAt;
        d.allocations = new ArrayList<>(allocations);
        d.refunds = new ArrayList<>(refunds);
        return d;
    }

    /** 주문에 배분. 주문 미수 한도는 서비스가 주문을 잠근 뒤 확인한다 — 여기서는 입금 쪽 한도만 */
    public void allocate(Long orderId, long value, LocalDateTime now) {
        requireActive();
        if (orderId == null || value <= 0) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
        }
        if (value > unallocatedAmount()) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_EXCEEDS_AMOUNT);
        }
        allocations.add(new DepositAllocation(null, id, orderId, value, now, null));
    }

    /** 배분 해제 — 그 금액은 다시 미배분이 된다. 해제한 배분을 돌려준다 */
    public DepositAllocation release(Long allocationId, LocalDateTime now) {
        requireActive();
        for (int i = 0; i < allocations.size(); i++) {
            DepositAllocation a = allocations.get(i);
            if (a.id() != null && a.id().equals(allocationId) && a.isActive()) {
                DepositAllocation released = a.release(now);
                allocations.set(i, released);
                return released;
            }
        }
        throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ALLOCATION_NOT_FOUND);
    }

    /** 환불이 남아 있으면 취소할 수 없다 — 이미 돌려준 돈이 있는데 입금이 없던 일이 되면 장부가 틀어진다 */
    public void cancel(String reason, LocalDateTime now) {
        requireActive();
        if (refundedAmount() > 0) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_HAS_REFUNDS);
        }
        if (reason == null || reason.isBlank() || reason.strip().length() > REASON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_CANCEL_REASON_REQUIRED);
        }
        status = DepositStatus.CANCELLED;
        cancelReason = reason.strip();
        cancelledAt = now;
    }

    /** 환불 기록(#1119). 미배분 안에서만, 환불일은 입금일~오늘 */
    public DepositRefund refund(LocalDate refundedOn, DepositMethod refundMethod, long value, String reason,
                                String byName, LocalDateTime now) {
        requireActive();
        if (refundedOn == null || refundMethod == null || refundedOn.isBefore(receivedOn)
            || refundedOn.isAfter(now.toLocalDate()) || value <= 0
            || reason == null || reason.isBlank() || reason.strip().length() > REASON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_REFUND_INVALID);
        }
        if (value > unallocatedAmount()) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_EXCEEDS_AMOUNT);
        }
        DepositRefund refund = new DepositRefund(null, id, refundedOn, refundMethod, value, reason.strip(),
            byName == null || byName.isBlank() ? null : byName.strip(), now, null, null);
        refunds.add(refund);
        return refund;
    }

    /** 환불 취소 — 그 금액은 다시 미배분이 된다 */
    public DepositRefund cancelRefund(Long refundId, String reason, LocalDateTime now) {
        requireActive();
        if (reason == null || reason.isBlank() || reason.strip().length() > REASON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_CANCEL_REASON_REQUIRED);
        }
        for (int i = 0; i < refunds.size(); i++) {
            DepositRefund r = refunds.get(i);
            if (r.id() != null && r.id().equals(refundId) && r.isActive()) {
                DepositRefund cancelled = r.cancel(reason.strip(), now);
                refunds.set(i, cancelled);
                return cancelled;
            }
        }
        throw new ShopBusinessException(ShopErrorCode.DEPOSIT_REFUND_NOT_FOUND);
    }

    /** 고객 미지정 입금에 고객을 정한다(#1119). 이미 고객이 있으면 바꾸지 않는다 */
    public void assignCustomer(Long newCustomerId) {
        requireActive();
        if (newCustomerId == null) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND);
        }
        if (customerId != null) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_CUSTOMER_ALREADY_SET);
        }
        customerId = newCustomerId;
    }

    /** 유효 환불 합. 취소된 입금은 0 */
    public long refundedAmount() {
        if (status != DepositStatus.ACTIVE) {
            return 0;
        }
        return refunds.stream().filter(DepositRefund::isActive).mapToLong(DepositRefund::amount).sum();
    }

    /** 유효 배분 합. 취소된 입금은 0 */
    public long allocatedAmount() {
        if (status != DepositStatus.ACTIVE) {
            return 0;
        }
        return allocations.stream().filter(DepositAllocation::isActive).mapToLong(DepositAllocation::amount).sum();
    }

    public long unallocatedAmount() {
        return status == DepositStatus.ACTIVE ? amount - allocatedAmount() - refundedAmount() : 0;
    }

    public boolean isActive() {
        return status == DepositStatus.ACTIVE;
    }

    private void requireActive() {
        if (status != DepositStatus.ACTIVE) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_CANCELLED);
        }
    }

    private static String optional(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.strip();
        if (v.length() > max) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_INVALID);
        }
        return v;
    }

    public Long getId() { return id; }
    public Long getBrandId() { return brandId; }
    public Long getCompanyId() { return companyId; }
    public Long getCustomerId() { return customerId; }
    public LocalDate getReceivedOn() { return receivedOn; }
    public DepositMethod getMethod() { return method; }
    public long getAmount() { return amount; }
    public String getDepositorName() { return depositorName; }
    public String getMemo() { return memo; }
    public Long getCreatedByAdminId() { return createdByAdminId; }
    public String getCreatedByName() { return createdByName; }
    public DepositStatus getStatus() { return status; }
    public String getCancelReason() { return cancelReason; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<DepositAllocation> getAllocations() { return List.copyOf(allocations); }
    public List<DepositRefund> getRefunds() { return List.copyOf(refunds); }
}

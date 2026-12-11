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
        return d;
    }

    public static ShopDeposit restore(Long id, Long brandId, Long companyId, Long customerId, LocalDate receivedOn,
                                      DepositMethod method, long amount, String depositorName, String memo,
                                      Long createdByAdminId, String createdByName, DepositStatus status,
                                      String cancelReason, LocalDateTime cancelledAt, LocalDateTime createdAt,
                                      List<DepositAllocation> allocations) {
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

    public void cancel(String reason, LocalDateTime now) {
        requireActive();
        if (reason == null || reason.isBlank() || reason.strip().length() > REASON_MAX) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_CANCEL_REASON_REQUIRED);
        }
        status = DepositStatus.CANCELLED;
        cancelReason = reason.strip();
        cancelledAt = now;
    }

    /** 유효 배분 합. 취소된 입금은 0 */
    public long allocatedAmount() {
        if (status != DepositStatus.ACTIVE) {
            return 0;
        }
        return allocations.stream().filter(DepositAllocation::isActive).mapToLong(DepositAllocation::amount).sum();
    }

    public long unallocatedAmount() {
        return status == DepositStatus.ACTIVE ? amount - allocatedAmount() : 0;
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
}

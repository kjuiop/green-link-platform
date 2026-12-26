package com.greenlink.shopcore.application.deposit.service;

import com.greenlink.shopcore.application.point.service.OrderPointSync;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.deposit.dto.AllocationLine;
import com.greenlink.shopcore.application.deposit.dto.DepositCommand;
import com.greenlink.shopcore.application.deposit.dto.RefundCommand;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.deposit.model.DepositAllocation;
import com.greenlink.shopcore.domain.deposit.model.DepositRefund;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.model.OrderLedger;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 입금 저장(#1113). 각 메서드가 한 트랜잭션 — 입금·배분·감사 로그가 함께 남거나 함께 롤백된다.
 *
 * <p>배분 한도는 대상 주문 행을 id 순으로 잠근 뒤(FOR UPDATE) 장부 매출과 유효 배분을 읽어 확인한다.
 * MySQL REPEATABLE READ 는 첫 일반 SELECT 때 스냅숏을 잡으므로, 잠그기 전에 일반 조회를 하지 않는다
 * (브랜드 권한·회사·고객 확인은 호출한 서비스가 트랜잭션 밖에서 먼저 한다).
 */
@Component
public class ShopDepositWriter {

    private final ShopDepositRepository depositRepository;
    private final ShopOrderRepository orderRepository;
    private final ShopLedgerRepository ledgerRepository;
    private final AuditRecorder audit;
    private final OrderPointSync pointSync;

    public ShopDepositWriter(ShopDepositRepository depositRepository, ShopOrderRepository orderRepository,
                             ShopLedgerRepository ledgerRepository, AuditRecorder audit, OrderPointSync pointSync) {
        this.depositRepository = depositRepository;
        this.orderRepository = orderRepository;
        this.ledgerRepository = ledgerRepository;
        this.audit = audit;
        this.pointSync = pointSync;
    }

    @Transactional
    public ShopDeposit register(Long brandId, Long companyId, DepositCommand cmd, Long adminId, String adminName,
                                LocalDateTime now) {
        ShopDeposit deposit = ShopDeposit.register(brandId, companyId, cmd.customerId(), cmd.receivedOn(),
            cmd.method(), cmd.amount(), cmd.depositorName(), cmd.memo(), adminId, adminName, now);
        Map<Long, Long> lines = applyAllocations(deposit, brandId, cmd.allocationsOrEmpty(), now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_CREATE, companyId, brandId, "DEPOSIT", saved.getId(),
            saved.getReceivedOn() + " · " + saved.getAmount() + "원 · 배분 " + lines.size() + "건"));
        pointSync.afterPayment(brandId, lines.keySet());
        return saved;
    }

    @Transactional
    public ShopDeposit allocate(Long brandId, Long depositId, List<AllocationLine> lines, LocalDateTime now) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        if (lines == null || lines.isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
        }
        Map<Long, Long> merged = applyAllocations(deposit, brandId, lines, now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_ALLOCATE, saved.getCompanyId(), brandId, "DEPOSIT", depositId,
            "배분 " + merged.size() + "건 · " + merged.values().stream().mapToLong(Long::longValue).sum() + "원"));
        pointSync.afterPayment(brandId, merged.keySet());
        return saved;
    }

    @Transactional
    public ShopDeposit release(Long brandId, Long depositId, Long allocationId, LocalDateTime now) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        DepositAllocation released = deposit.release(allocationId, now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_RELEASE, saved.getCompanyId(), brandId, "DEPOSIT", depositId,
            "주문 " + released.orderId() + " · " + released.amount() + "원"));
        pointSync.afterPayment(brandId, java.util.List.of(released.orderId()));
        return saved;
    }

    @Transactional
    public ShopDeposit cancel(Long brandId, Long depositId, String reason, LocalDateTime now) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        deposit.cancel(reason, now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_CANCEL, saved.getCompanyId(), brandId, "DEPOSIT", depositId,
            saved.getAmount() + "원 · " + saved.getCancelReason()));
        // 취소된 입금의 배분 주문 — 미수가 생기면 적립 취소
        pointSync.afterPayment(brandId, saved.getAllocations().stream().map(DepositAllocation::orderId).toList());
        return saved;
    }

    @Transactional
    public ShopDeposit refund(Long brandId, Long depositId, RefundCommand cmd, String adminName, LocalDateTime now) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        DepositRefund refund = deposit.refund(cmd.refundedOn(), cmd.method(), cmd.amount(), cmd.reason(), adminName, now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_REFUND, saved.getCompanyId(), brandId, "DEPOSIT", depositId,
            refund.refundedOn() + " · " + refund.amount() + "원 · " + refund.reason()));
        return saved;
    }

    @Transactional
    public ShopDeposit cancelRefund(Long brandId, Long depositId, Long refundId, String reason, LocalDateTime now) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        DepositRefund cancelled = deposit.cancelRefund(refundId, reason, now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_REFUND_CANCEL, saved.getCompanyId(), brandId, "DEPOSIT", depositId,
            cancelled.amount() + "원 · " + cancelled.cancelReason()));
        return saved;
    }

    /** 고객이 이 브랜드 고객인지는 호출한 서비스가 트랜잭션 밖에서 확인한다 */
    @Transactional
    public ShopDeposit assignCustomer(Long brandId, Long depositId, Long customerId) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        deposit.assignCustomer(customerId);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_CUSTOMER_ASSIGN, saved.getCompanyId(), brandId, "DEPOSIT",
            depositId, "고객 " + customerId));
        return saved;
    }

    /**
     * 선수금 사용(#1119): 그 고객의 미배분 입금을 id 순으로 잠그고 → 주문을 잠근 뒤(추가 배분과 같은 순서) 오래된 입금부터 배분.
     * 새 입금은 만들지 않는다 — 선수금 사용은 신규 현금입금이 아니다(T-016). requested 가 없으면 min(미수, 선수금).
     */
    @Transactional
    public long usePrepaid(Long brandId, Long orderId, Long customerId, Long requested, LocalDateTime now) {
        List<ShopDeposit> deposits = depositRepository.lockPrepaidDeposits(brandId, customerId);
        ShopOrder order = lockOrder(brandId, orderId);
        if (!customerId.equals(order.getCustomerId())) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ORDER_NO_CUSTOMER);
        }
        long prepaid = deposits.stream().mapToLong(ShopDeposit::unallocatedAmount).sum();
        if (prepaid <= 0) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_NO_PREPAID);
        }
        long outstanding = ledgerRepository.totalsOf(orderId).sale()
            - depositRepository.allocatedByOrder(List.of(orderId)).getOrDefault(orderId, 0L);
        if (outstanding <= 0) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
        }
        long use;
        if (requested == null) {
            use = Math.min(outstanding, prepaid);
        } else if (requested <= 0) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
        } else if (requested > outstanding) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
        } else if (requested > prepaid) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_EXCEEDS_AMOUNT);
        } else {
            use = requested;
        }
        long left = use;
        int used = 0;
        for (ShopDeposit d : deposits) {
            if (left == 0) {
                break;
            }
            long take = Math.min(left, d.unallocatedAmount());
            d.allocate(orderId, take, now);
            depositRepository.save(d);
            left -= take;
            used++;
        }
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_PREPAID_USE, order.getCompanyId(), brandId, "ORDER", orderId,
            order.getOrderNo() + " · " + use + "원 · 입금 " + used + "건"));
        pointSync.afterPayment(brandId, java.util.List.of(orderId));
        return use;
    }

    private ShopOrder lockOrder(Long brandId, Long orderId) {
        ShopOrder order = orderRepository.findByIdForUpdate(orderId)
            .filter(o -> brandId.equals(o.getBrandId()))
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.getIntake().channel() == OrderChannel.AI_FLOWER) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ORDER_PG);
        }
        return order;
    }

    private ShopDeposit lockDeposit(Long brandId, Long depositId) {
        return depositRepository.findByIdForUpdate(depositId)
            .filter(d -> brandId.equals(d.getBrandId()))
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.DEPOSIT_NOT_FOUND));
    }

    /** 같은 주문 줄은 합친다. 주문을 id 순으로 잠그고, 미수금(장부 매출 − 유효 배분) 안에서만 배분한다 */
    private Map<Long, Long> applyAllocations(ShopDeposit deposit, Long brandId, List<AllocationLine> lines,
                                             LocalDateTime now) {
        Map<Long, Long> merged = new LinkedHashMap<>();
        for (AllocationLine line : lines) {
            if (line == null || line.orderId() == null || line.amount() <= 0) {
                throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ALLOCATION_INVALID);
            }
            merged.merge(line.orderId(), line.amount(), Long::sum);
        }
        if (merged.isEmpty()) {
            return merged;
        }
        List<Long> ids = merged.keySet().stream().sorted().toList();
        for (Long id : ids) {
            lockOrder(brandId, id);
        }
        Map<Long, OrderLedger.Totals> totals = ledgerRepository.totalsOf(ids);
        Map<Long, Long> allocated = depositRepository.allocatedByOrder(ids);
        for (Long id : ids) {
            long outstanding = totals.getOrDefault(id, OrderLedger.Totals.ZERO).sale() - allocated.getOrDefault(id, 0L);
            if (merged.get(id) > outstanding) {
                throw new ShopBusinessException(ShopErrorCode.DEPOSIT_EXCEEDS_RECEIVABLE);
            }
        }
        merged.forEach((orderId, amount) -> deposit.allocate(orderId, amount, now));
        return merged;
    }
}

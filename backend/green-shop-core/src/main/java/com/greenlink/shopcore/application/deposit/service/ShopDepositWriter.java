package com.greenlink.shopcore.application.deposit.service;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.deposit.dto.AllocationLine;
import com.greenlink.shopcore.application.deposit.dto.DepositCommand;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.deposit.model.DepositAllocation;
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

    public ShopDepositWriter(ShopDepositRepository depositRepository, ShopOrderRepository orderRepository,
                             ShopLedgerRepository ledgerRepository, AuditRecorder audit) {
        this.depositRepository = depositRepository;
        this.orderRepository = orderRepository;
        this.ledgerRepository = ledgerRepository;
        this.audit = audit;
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
        return saved;
    }

    @Transactional
    public ShopDeposit release(Long brandId, Long depositId, Long allocationId, LocalDateTime now) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        DepositAllocation released = deposit.release(allocationId, now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_RELEASE, saved.getCompanyId(), brandId, "DEPOSIT", depositId,
            "주문 " + released.orderId() + " · " + released.amount() + "원"));
        return saved;
    }

    @Transactional
    public ShopDeposit cancel(Long brandId, Long depositId, String reason, LocalDateTime now) {
        ShopDeposit deposit = lockDeposit(brandId, depositId);
        deposit.cancel(reason, now);
        ShopDeposit saved = depositRepository.save(deposit);
        audit.record(AuditEntry.of(AuditAction.DEPOSIT_CANCEL, saved.getCompanyId(), brandId, "DEPOSIT", depositId,
            saved.getAmount() + "원 · " + saved.getCancelReason()));
        return saved;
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
            ShopOrder order = orderRepository.findByIdForUpdate(id)
                .filter(o -> brandId.equals(o.getBrandId()))
                .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
            if (order.getIntake().channel() == OrderChannel.AI_FLOWER) {
                throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ORDER_PG);
            }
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

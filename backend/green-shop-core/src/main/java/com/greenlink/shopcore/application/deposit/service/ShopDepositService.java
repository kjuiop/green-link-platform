package com.greenlink.shopcore.application.deposit.service;

import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.AllocationLine;
import com.greenlink.shopcore.application.deposit.dto.CustomerStatementView;
import com.greenlink.shopcore.application.deposit.dto.DepositCommand;
import com.greenlink.shopcore.application.deposit.dto.DepositListView;
import com.greenlink.shopcore.application.deposit.dto.DepositView;
import com.greenlink.shopcore.application.deposit.dto.OrderDepositView;
import com.greenlink.shopcore.application.deposit.dto.PrepaidListView;
import com.greenlink.shopcore.application.deposit.dto.RefundCommand;
import com.greenlink.shopcore.application.deposit.dto.ReceivableListView;
import com.greenlink.shopcore.application.deposit.usecase.ShopDepositUseCase;
import com.greenlink.shopcore.domain.brand.model.ShopBrand;
import com.greenlink.shopcore.domain.brand.port.ShopBrandRepository;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.deposit.model.DepositAllocation;
import com.greenlink.shopcore.domain.deposit.model.DepositRefund;
import com.greenlink.shopcore.domain.deposit.model.PrepaidBalance;
import com.greenlink.shopcore.domain.deposit.model.PrepaidPage;
import com.greenlink.shopcore.domain.deposit.model.ReceivableStatus;
import com.greenlink.shopcore.domain.deposit.model.OrderReceivable;
import com.greenlink.shopcore.domain.deposit.model.ReceivablePage;
import com.greenlink.shopcore.domain.deposit.model.ShopDeposit;
import com.greenlink.shopcore.domain.deposit.model.ShopDepositPage;
import com.greenlink.shopcore.domain.deposit.port.ShopDepositRepository;
import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 입금·배분·미수(#1113). 쓰기는 권한·고객 확인과 직원 이름 조회(외부 호출 가능)를 트랜잭션 밖에서 하고
 * {@link ShopDepositWriter} 의 트랜잭션에 넘긴다.
 */
@Service
public class ShopDepositService implements ShopDepositUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopDepositService.class);
    static final int MAX_SIZE = 100;

    private final ShopDepositWriter writer;
    private final ShopDepositRepository depositRepository;
    private final ShopOrderRepository orderRepository;
    private final ShopLedgerRepository ledgerRepository;
    private final ShopCustomerRepository customerRepository;
    private final ShopBrandRepository brandRepository;
    private final BrandAccessUseCase brandAccess;
    private final IdentityVerifier identityVerifier;
    private final Clock clock;

    public ShopDepositService(ShopDepositWriter writer, ShopDepositRepository depositRepository,
                              ShopOrderRepository orderRepository, ShopLedgerRepository ledgerRepository,
                              ShopCustomerRepository customerRepository, ShopBrandRepository brandRepository,
                              BrandAccessUseCase brandAccess, IdentityVerifier identityVerifier, Clock clock) {
        this.writer = writer;
        this.depositRepository = depositRepository;
        this.orderRepository = orderRepository;
        this.ledgerRepository = ledgerRepository;
        this.customerRepository = customerRepository;
        this.brandRepository = brandRepository;
        this.brandAccess = brandAccess;
        this.identityVerifier = identityVerifier;
        this.clock = clock;
    }

    @Override
    public DepositView register(ManagementActor actor, Long brandId, DepositCommand command) {
        requireAccess(actor, brandId);
        if (command == null) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_INVALID);
        }
        if (command.customerId() != null) {
            findCustomer(brandId, command.customerId());
        }
        Long companyId = brandRepository.findById(brandId).map(ShopBrand::getCompanyId).orElse(null);
        ShopDeposit saved = writer.register(brandId, companyId, command, actor.adminId(), adminName(actor.adminId()),
            LocalDateTime.now(clock));
        return view(brandId, saved);
    }

    @Override
    public DepositView allocate(ManagementActor actor, Long brandId, Long depositId, List<AllocationLine> lines) {
        requireAccess(actor, brandId);
        return view(brandId, writer.allocate(brandId, depositId, lines, LocalDateTime.now(clock)));
    }

    @Override
    public DepositView release(ManagementActor actor, Long brandId, Long depositId, Long allocationId) {
        requireAccess(actor, brandId);
        return view(brandId, writer.release(brandId, depositId, allocationId, LocalDateTime.now(clock)));
    }

    @Override
    public DepositView cancel(ManagementActor actor, Long brandId, Long depositId, String reason) {
        requireAccess(actor, brandId);
        return view(brandId, writer.cancel(brandId, depositId, reason, LocalDateTime.now(clock)));
    }

    @Override
    @Transactional(readOnly = true)
    public DepositListView monthly(ManagementActor actor, Long brandId, YearMonth month, int page, int size) {
        requireAccess(actor, brandId);
        LocalDate from = month.atDay(1);
        LocalDate to = month.plusMonths(1).atDay(1);
        ShopDepositPage result = depositRepository.findByReceivedOn(brandId, from, to, Math.max(page, 0), safeSize(size));
        Map<Long, String> customers = customerNames(brandId, result.items().stream()
            .map(ShopDeposit::getCustomerId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, String> orderNos = orderNos(brandId, result.items().stream()
            .flatMap(d -> d.getAllocations().stream()).map(DepositAllocation::orderId).collect(Collectors.toSet()));
        List<DepositView> items = result.items().stream()
            // customers 가 불변 Map.of() 일 수 있어 null 키로 조회하면 NPE — 고객 미지정 입금은 조회하지 않는다(#1117)
            .map(d -> toView(d, d.getCustomerId() == null ? null : customers.get(d.getCustomerId()), orderNos)).toList();
        return new DepositListView(items, result.totalCount(), result.totalAmount());
    }

    @Override
    @Transactional(readOnly = true)
    public DepositView get(ManagementActor actor, Long brandId, Long depositId) {
        requireAccess(actor, brandId);
        ShopDeposit deposit = depositRepository.findByIdAndBrandId(depositId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.DEPOSIT_NOT_FOUND));
        return view(brandId, deposit);
    }

    @Override
    @Transactional(readOnly = true)
    public ReceivableListView receivables(ManagementActor actor, Long brandId, Long customerId, int page, int size) {
        requireAccess(actor, brandId);
        ReceivablePage result = depositRepository.findReceivables(brandId, customerId, Math.max(page, 0), safeSize(size));
        List<Long> ids = result.items().stream().map(OrderReceivable::orderId).toList();
        Map<Long, ShopOrder> orders = ids.isEmpty() ? Map.of()
            : orderRepository.findAllByBrandIdAndIdIn(brandId, ids).stream()
                .collect(Collectors.toMap(ShopOrder::getId, Function.identity()));
        List<ReceivableListView.Row> rows = result.items().stream().filter(r -> orders.containsKey(r.orderId()))
            .map(r -> new ReceivableListView.Row(r, orders.get(r.orderId()))).toList();
        return new ReceivableListView(rows, result.totalCount(), result.totalOutstanding());
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDepositView order(ManagementActor actor, Long brandId, Long orderId) {
        requireAccess(actor, brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        long sale = ledgerRepository.totalsOf(orderId).sale();
        long allocated = depositRepository.allocatedByOrder(List.of(orderId)).getOrDefault(orderId, 0L);
        OrderReceivable receivable = new OrderReceivable(orderId, sale, allocated);
        ReceivableStatus status = receivable.status(order.getIntake().channel());
        long prepaid = order.getCustomerId() == null || status == ReceivableStatus.PG ? 0
            : depositRepository.prepaidOf(brandId, order.getCustomerId());
        return new OrderDepositView(orderId, receivable, status, depositRepository.allocationsOfOrder(orderId), prepaid);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerStatementView customerStatement(ManagementActor actor, Long brandId, Long customerId) {
        requireAccess(actor, brandId);
        ShopCustomer customer = findCustomer(brandId, customerId);
        List<LedgerEntry> sales = ledgerRepository.customerSales(brandId, customerId);
        List<ShopDeposit> deposits = depositRepository.findByCustomer(brandId, customerId).stream()
            .filter(ShopDeposit::isActive).toList();
        Map<Long, String> orderNos = orderNos(brandId, sales.stream().map(LedgerEntry::orderId).collect(Collectors.toSet()));

        record Pending(LocalDate day, int typeOrder, LocalDateTime at, CustomerStatementView.LineType type, Long refId,
                       String label, String note, long amount) {}
        List<Pending> pending = new ArrayList<>();
        for (LedgerEntry e : sales) {
            pending.add(new Pending(e.occurredAt().toLocalDate(), 0, e.occurredAt(), CustomerStatementView.LineType.SALE,
                e.orderId(), orderNos.getOrDefault(e.orderId(), "#" + e.orderId()), e.reason().name(), e.amount()));
        }
        for (ShopDeposit d : deposits) {
            pending.add(new Pending(d.getReceivedOn(), 1, d.getReceivedOn().atStartOfDay(),
                CustomerStatementView.LineType.DEPOSIT, d.getId(), d.getMethod().name(), d.getDepositorName(), -d.getAmount()));
        }
        for (ShopDeposit d : deposits) {
            for (DepositRefund r : d.getRefunds()) {
                if (r.isActive()) {
                    pending.add(new Pending(r.refundedOn(), 2, r.refundedOn().atStartOfDay(),
                        CustomerStatementView.LineType.REFUND, d.getId(), r.method().name(), r.reason(), r.amount()));
                }
            }
        }
        // 같은 날이면 매출 → 입금 → 환불 순 — 당일 주문·당일 입금이 잠깐 음수 잔액으로 보이지 않게
        pending.sort(Comparator.comparing(Pending::day).thenComparingInt(Pending::typeOrder)
            .thenComparing(Pending::at).thenComparing(Pending::refId));
        long balance = 0;
        long saleTotal = 0;
        long depositTotal = 0;
        long refundTotal = 0;
        List<CustomerStatementView.Line> lines = new ArrayList<>();
        for (Pending p : pending) {
            balance += p.amount();
            switch (p.type()) {
                case SALE -> saleTotal += p.amount();
                case DEPOSIT -> depositTotal -= p.amount();
                case REFUND -> refundTotal += p.amount();
            }
            lines.add(new CustomerStatementView.Line(p.at(), p.type(), p.refId(), p.label(), p.note(), p.amount(), balance));
        }
        return new CustomerStatementView(customerId, customer.getName(), saleTotal, depositTotal, refundTotal, balance,
            depositRepository.prepaidOf(brandId, customerId), lines);
    }

    @Override
    public DepositView refund(ManagementActor actor, Long brandId, Long depositId, RefundCommand command) {
        requireAccess(actor, brandId);
        if (command == null) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_REFUND_INVALID);
        }
        return view(brandId, writer.refund(brandId, depositId, command, adminName(actor.adminId()), LocalDateTime.now(clock)));
    }

    @Override
    public DepositView cancelRefund(ManagementActor actor, Long brandId, Long depositId, Long refundId, String reason) {
        requireAccess(actor, brandId);
        return view(brandId, writer.cancelRefund(brandId, depositId, refundId, reason, LocalDateTime.now(clock)));
    }

    @Override
    public DepositView assignCustomer(ManagementActor actor, Long brandId, Long depositId, Long customerId) {
        requireAccess(actor, brandId);
        if (customerId == null) {
            throw new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND);
        }
        findCustomer(brandId, customerId);
        return view(brandId, writer.assignCustomer(brandId, depositId, customerId));
    }

    @Override
    public long usePrepaid(ManagementActor actor, Long brandId, Long orderId, Long amount) {
        requireAccess(actor, brandId);
        ShopOrder order = orderRepository.findByIdAndBrandId(orderId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
        if (order.getIntake().channel() == OrderChannel.AI_FLOWER) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ORDER_PG);
        }
        if (order.getCustomerId() == null) {
            throw new ShopBusinessException(ShopErrorCode.DEPOSIT_ORDER_NO_CUSTOMER);
        }
        return writer.usePrepaid(brandId, orderId, order.getCustomerId(), amount, LocalDateTime.now(clock));
    }

    @Override
    @Transactional(readOnly = true)
    public PrepaidListView prepaid(ManagementActor actor, Long brandId, int page, int size) {
        requireAccess(actor, brandId);
        PrepaidPage result = depositRepository.findPrepaid(brandId, Math.max(page, 0), safeSize(size));
        Map<Long, String> names = customerNames(brandId,
            result.items().stream().map(PrepaidBalance::customerId).collect(Collectors.toSet()));
        return new PrepaidListView(result.items().stream()
            .map(b -> new PrepaidListView.Row(b.customerId(), names.get(b.customerId()), b.balance())).toList(),
            result.totalCount(), result.totalBalance());
    }

    private DepositView view(Long brandId, ShopDeposit deposit) {
        String customerName = deposit.getCustomerId() == null ? null
            : customerRepository.findByIdAndBrandId(deposit.getCustomerId(), brandId).map(ShopCustomer::getName).orElse(null);
        Map<Long, String> orderNos = orderNos(brandId,
            deposit.getAllocations().stream().map(DepositAllocation::orderId).collect(Collectors.toSet()));
        return toView(deposit, customerName, orderNos);
    }

    private static DepositView toView(ShopDeposit d, String customerName, Map<Long, String> orderNos) {
        return new DepositView(d, customerName, d.getAllocations().stream()
            .map(a -> new DepositView.Allocation(a, orderNos.get(a.orderId()))).toList());
    }

    private Map<Long, String> orderNos(Long brandId, Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return orderRepository.findAllByBrandIdAndIdIn(brandId, new HashSet<>(ids)).stream()
            .collect(Collectors.toMap(ShopOrder::getId, ShopOrder::getOrderNo));
    }

    private Map<Long, String> customerNames(Long brandId, Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return customerRepository.findAllByBrandIdAndIdIn(brandId, ids).stream()
            .filter(c -> c.getName() != null)
            .collect(Collectors.toMap(ShopCustomer::getId, ShopCustomer::getName));
    }

    private ShopCustomer findCustomer(Long brandId, Long customerId) {
        return customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
    }

    private static int safeSize(int size) {
        return Math.min(Math.max(size, 1), MAX_SIZE);
    }

    private void requireAccess(ManagementActor actor, Long brandId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
    }

    /** 등록자 이름 스냅샷. 조회 실패는 이름 없이 등록(입금 기록을 막지 않는다) */
    private String adminName(Long adminId) {
        if (adminId == null) {
            return null;
        }
        try {
            return identityVerifier.getAccounts(List.of(adminId)).stream().findFirst()
                .map(AccountProfile::name).orElse(null);
        } catch (RuntimeException e) {
            log.warn("입금 등록자 이름 조회 실패 — 이름 없이 등록: adminId={}, {}", adminId, e.getMessage());
            return null;
        }
    }
}

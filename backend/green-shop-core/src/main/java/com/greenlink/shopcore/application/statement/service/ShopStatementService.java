package com.greenlink.shopcore.application.statement.service;

import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.application.deposit.usecase.ShopInvoiceUseCase;
import com.greenlink.shopcore.application.statement.dto.StatementListView;
import com.greenlink.shopcore.application.statement.usecase.ShopStatementUseCase;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.statement.model.ShopStatement;
import com.greenlink.shopcore.domain.statement.model.StatementLine;
import com.greenlink.shopcore.domain.statement.port.ShopStatementRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 월말 거래명세표(#1201). 대상·금액은 월말 청구서(#1121)와 같은 계산을 쓴다 — 청구서에 보이는 주문만, 매출은 장부 그대로.
 * 처리자 이름(온우림 계정 조회, 외부 호출)은 트랜잭션 밖에서 읽고, 저장은 {@link ShopStatementWriter} 한 트랜잭션으로.
 */
@Service
public class ShopStatementService implements ShopStatementUseCase {

    private static final Logger log = LoggerFactory.getLogger(ShopStatementService.class);

    private final BrandAccessUseCase brandAccess;
    private final ShopInvoiceUseCase invoiceUseCase;
    private final ShopCustomerRepository customerRepository;
    private final ShopOrderRepository orderRepository;
    private final ShopLedgerRepository ledgerRepository;
    private final ShopStatementRepository statementRepository;
    private final IdentityVerifier identityVerifier;
    private final ShopStatementWriter writer;
    private final Clock clock;

    public ShopStatementService(BrandAccessUseCase brandAccess, ShopInvoiceUseCase invoiceUseCase,
                                ShopCustomerRepository customerRepository, ShopOrderRepository orderRepository,
                                ShopLedgerRepository ledgerRepository, ShopStatementRepository statementRepository,
                                IdentityVerifier identityVerifier, ShopStatementWriter writer, Clock clock) {
        this.brandAccess = brandAccess;
        this.invoiceUseCase = invoiceUseCase;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.ledgerRepository = ledgerRepository;
        this.statementRepository = statementRepository;
        this.identityVerifier = identityVerifier;
        this.writer = writer;
        this.clock = clock;
    }

    @Override
    public StatementListView list(ManagementActor actor, Long brandId, Long customerId, YearMonth month) {
        requireCustomer(actor, brandId, customerId, month);
        return view(actor, brandId, customerId, month);
    }

    @Override
    public StatementListView issue(ManagementActor actor, Long brandId, Long customerId, YearMonth month,
                                   List<Long> orderIds, String externalNo, String memo) {
        requireCustomer(actor, brandId, customerId, month);
        Set<Long> ids = orderIds == null ? Set.of() : new LinkedHashSet<>(orderIds);
        if (ids.isEmpty() || ids.contains(null)) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_INVALID);
        }
        // 청구서와 같은 대상: 이 고객의 이 달 주문(첫 매출 기록일 기준)·매출 > 0
        InvoiceView invoice = invoiceUseCase.invoice(actor, brandId, customerId, month, ids);
        if (invoice.orders().size() != ids.size()) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_ORDER_NOT_ELIGIBLE);
        }
        Map<Long, ShopOrder> orders = orderRepository.findAllByBrandIdAndIdIn(brandId, ids).stream()
            .collect(Collectors.toMap(ShopOrder::getId, Function.identity()));
        if (orders.size() != ids.size()
            || orders.values().stream().anyMatch(o -> o.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED)) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_ORDER_NOT_ELIGIBLE);
        }
        if (!statementRepository.findActiveLinesByOrderIds(brandId, ids).isEmpty()) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_ORDER_DUPLICATE);
        }
        Map<Long, Long> sales = new LinkedHashMap<>();
        invoice.orders().forEach(o -> sales.put(o.orderId(), o.sale()));
        List<ShopOrder> ordered = sales.keySet().stream().map(orders::get).toList();
        String name = adminName(actor.adminId());
        guard(() -> writer.issue(brandId, customerId, month, ordered, sales, externalNo, memo, actor.adminId(), name,
            now()));
        return view(actor, brandId, customerId, month);
    }

    @Override
    public StatementListView voidStatement(ManagementActor actor, Long brandId, Long statementId, String reason) {
        if (!canVoid(actor)) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_VOID_FORBIDDEN);
        }
        ShopStatement statement = load(actor, brandId, statementId);
        List<Long> orderIds = statementRepository.findLines(List.of(statementId)).stream()
            .map(StatementLine::getOrderId).toList();
        Map<Long, ShopOrder> orders = orderIds.isEmpty() ? Map.of()
            : orderRepository.findAllByBrandIdAndIdIn(brandId, orderIds).stream()
                .collect(Collectors.toMap(ShopOrder::getId, Function.identity()));
        String name = adminName(actor.adminId());
        guard(() -> {
            writer.voidStatement(brandId, statementId, orders, reason, actor.adminId(), name, now());
            return null;
        });
        return view(actor, brandId, statement.getCustomerId(), statement.getMonth());
    }

    @Override
    public StatementListView markDelivered(ManagementActor actor, Long brandId, Long statementId, boolean delivered) {
        ShopStatement statement = load(actor, brandId, statementId);
        String name = adminName(actor.adminId());
        guard(() -> {
            writer.markDelivered(brandId, statementId, delivered, name, now());
            return null;
        });
        return view(actor, brandId, statement.getCustomerId(), statement.getMonth());
    }

    /** 명세표 취소는 대표(파트너)·슈퍼관리자만 — 증빙 되돌리기(#1200)와 같은 기준 */
    static boolean canVoid(ManagementActor actor) {
        return actor.role() == ShopRole.SUPER_ADMIN || actor.role() == ShopRole.PARTNER_ADMIN;
    }

    private void requireCustomer(ManagementActor actor, Long brandId, Long customerId, YearMonth month) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        if (month == null) {
            throw new ShopBusinessException(ShopErrorCode.INVOICE_MONTH_INVALID);
        }
        customerRepository.findByIdAndBrandId(customerId, brandId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.CUSTOMER_NOT_FOUND));
    }

    private ShopStatement load(ManagementActor actor, Long brandId, Long statementId) {
        brandAccess.requireAccess(actor.adminId(), actor.role(), actor.companyId(), brandId);
        return statementRepository.findById(brandId, statementId)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.STATEMENT_NOT_FOUND));
    }

    private StatementListView view(ManagementActor actor, Long brandId, Long customerId, YearMonth month) {
        List<ShopStatement> statements = statementRepository.findAllByCustomerAndMonth(brandId, customerId, month);
        if (statements.isEmpty()) {
            return new StatementListView(List.of(), Map.of(), canVoid(actor));
        }
        Map<Long, List<StatementLine>> linesByStatement = statementRepository
            .findLines(statements.stream().map(ShopStatement::getId).toList()).stream()
            .collect(Collectors.groupingBy(StatementLine::getStatementId));
        // 지금 매출(장부)·취소 여부 — 발행 당시와 다르면 '변경됨'
        Map<Long, Long> currentSale = new HashMap<>();
        for (LedgerEntry e : ledgerRepository.customerSales(brandId, customerId)) {
            currentSale.merge(e.orderId(), e.amount(), Long::sum);
        }
        Set<Long> orderIds = linesByStatement.values().stream().flatMap(List::stream).map(StatementLine::getOrderId)
            .collect(Collectors.toSet());
        Set<Long> cancelled = orderRepository.findAllByBrandIdAndIdIn(brandId, orderIds).stream()
            .filter(o -> o.getOrderStatus() == ShopCustomerOrderStatus.CANCELLED).map(ShopOrder::getId)
            .collect(Collectors.toSet());

        Map<Long, String> locked = new LinkedHashMap<>();
        List<StatementListView.Statement> result = statements.stream().map(s -> {
            List<StatementListView.Line> lines = linesByStatement.getOrDefault(s.getId(), List.of()).stream()
                .map(l -> new StatementListView.Line(l.getOrderId(), l.getOrderNo(), l.getSaleAmount(),
                    currentSale.getOrDefault(l.getOrderId(), 0L), cancelled.contains(l.getOrderId())))
                .toList();
            if (s.isIssued()) {
                lines.forEach(l -> locked.put(l.orderId(), s.getStatementNo()));
            }
            boolean changed = s.isIssued() && lines.stream().anyMatch(StatementListView.Line::changed);
            return new StatementListView.Statement(s, lines, changed);
        }).toList();
        return new StatementListView(result, locked, canVoid(actor));
    }

    /** 동시에 처리하면(유일 제약·버전) 나중 사람은 '먼저 처리했어요' */
    private static void guard(java.util.function.Supplier<?> work) {
        try {
            work.get();
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException e) {
            throw new ShopBusinessException(ShopErrorCode.STATEMENT_STATE);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private String adminName(Long adminId) {
        if (adminId == null) {
            return null;
        }
        try {
            return identityVerifier.getAccounts(List.of(adminId)).stream().findFirst()
                .map(AccountProfile::name).orElse(null);
        } catch (RuntimeException e) {
            log.warn("거래명세표 처리자 이름 조회 실패 — 이름 없이 기록: adminId={}, {}", adminId, e.getMessage());
            return null;
        }
    }
}

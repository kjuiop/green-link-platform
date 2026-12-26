package com.greenlink.shopcore.application.statement;

import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.deposit.dto.InvoiceView;
import com.greenlink.shopcore.application.deposit.usecase.ShopInvoiceUseCase;
import com.greenlink.shopcore.application.evidence.ShopOrderEvidenceServiceTest.Evidences;
import com.greenlink.shopcore.application.evidence.ShopOrderEvidenceServiceTest.Issues;
import com.greenlink.shopcore.application.evidence.service.ShopOrderEvidenceService;
import com.greenlink.shopcore.application.evidence.service.ShopOrderEvidenceWriter;
import com.greenlink.shopcore.application.statement.dto.StatementListView;
import com.greenlink.shopcore.application.statement.service.ShopStatementService;
import com.greenlink.shopcore.application.statement.service.ShopStatementWriter;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.EvidenceType;
import com.greenlink.shopcore.domain.ledger.model.LedgerEntry;
import com.greenlink.shopcore.domain.ledger.port.ShopLedgerRepository;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.statement.model.ShopStatement;
import com.greenlink.shopcore.domain.statement.model.StatementLine;
import com.greenlink.shopcore.domain.statement.model.StatementStatus;
import com.greenlink.shopcore.domain.statement.port.ShopStatementRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/** 월말 거래명세표(#1201) — 발행·중복 방지·취소·변경 감지·개별 되돌리기 차단 */
class ShopStatementServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 31, 18, 0);
    private static final YearMonth DEC = YearMonth.of(2026, 12);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);
    private static final ManagementActor BRAND = new ManagementActor(11L, 7L, ShopRole.BRAND_ADMIN);

    /** 저장소 흉내 — 유효한 줄의 같은 주문, 같은 번호는 유일 제약 위반 */
    static class Statements implements ShopStatementRepository {
        final Map<Long, ShopStatement> rows = new HashMap<>();
        final List<StatementLine> lines = new ArrayList<>();

        public ShopStatement save(ShopStatement s) {
            Long id = s.getId();
            if (id == null) {
                if (rows.values().stream().anyMatch(r -> r.getStatementNo().equals(s.getStatementNo()))) {
                    throw new DataIntegrityViolationException("uk no");
                }
                id = (long) rows.size() + 1;
            }
            ShopStatement saved = ShopStatement.restore(id, s.getBrandId(), s.getCustomerId(), s.getMonth(),
                s.getStatementNo(), s.getOrderCount(), s.getTotalAmount(), s.getStatus(), s.getExternalNo(), s.getMemo(),
                s.getIssuedAt(), s.getIssuedByAdminId(), s.getIssuedByName(), s.getDeliveredAt(), s.getDeliveredByName(),
                s.getVoidedAt(), s.getVoidedByName(), s.getVoidReason());
            rows.put(id, saved);
            return saved;
        }
        public Optional<ShopStatement> findById(Long brandId, Long id) { return Optional.ofNullable(rows.get(id)); }
        public List<ShopStatement> findAllByCustomerAndMonth(Long brandId, Long customerId, YearMonth month) {
            return rows.values().stream().filter(s -> s.getCustomerId().equals(customerId) && s.getMonth().equals(month))
                .sorted((a, b) -> Long.compare(b.getId(), a.getId())).toList();
        }
        public long countByMonth(Long brandId, YearMonth month) {
            return rows.values().stream().filter(s -> s.getMonth().equals(month)).count();
        }
        public List<StatementLine> saveLines(List<StatementLine> ls) {
            List<StatementLine> out = new ArrayList<>();
            for (StatementLine l : ls) {
                if (l.getId() == null) {
                    if (l.isActive() && lines.stream().anyMatch(x -> x.isActive() && x.getOrderId().equals(l.getOrderId()))) {
                        throw new DataIntegrityViolationException("uk active");
                    }
                    StatementLine s = StatementLine.restore((long) lines.size() + 1, l.getBrandId(), l.getStatementId(),
                        l.getOrderId(), l.getOrderNo(), l.getSaleAmount(), true);
                    lines.add(s);
                    out.add(s);
                } else {
                    out.add(l); // 같은 객체(release 반영)
                }
            }
            return out;
        }
        public List<StatementLine> findLines(Collection<Long> ids) {
            return lines.stream().filter(l -> ids.contains(l.getStatementId())).toList();
        }
        public List<StatementLine> findActiveLinesByOrderIds(Long brandId, Collection<Long> orderIds) {
            return lines.stream().filter(l -> l.isActive() && orderIds.contains(l.getOrderId())).toList();
        }
    }

    Statements statements = new Statements();
    Evidences evidences = new Evidences();
    Issues issues = new Issues();
    ShopOrderRepository orderRepository = mock(ShopOrderRepository.class);
    ShopCustomerRepository customers = mock(ShopCustomerRepository.class);
    ShopLedgerRepository ledger = mock(ShopLedgerRepository.class);
    ShopInvoiceUseCase invoice = mock(ShopInvoiceUseCase.class);
    BrandAccessUseCase brandAccess = mock(BrandAccessUseCase.class);
    IdentityVerifier identity = mock(IdentityVerifier.class);
    Map<Long, ShopOrder> orders = new HashMap<>();
    Map<Long, Long> sales = new HashMap<>();
    ShopOrderEvidenceWriter evidenceWriter;
    ShopStatementService service;
    ShopOrderEvidenceService evidenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        evidenceWriter = new ShopOrderEvidenceWriter(evidences, issues, mock(AuditRecorder.class));
        service = new ShopStatementService(brandAccess, invoice, customers, orderRepository, ledger, statements, identity,
            new ShopStatementWriter(statements, evidenceWriter), clock);
        evidenceService = new ShopOrderEvidenceService(brandAccess, orderRepository, evidences, issues, identity,
            evidenceWriter, clock);
        given(customers.findByIdAndBrandId(3L, 1L)).willReturn(Optional.of(mock(ShopCustomer.class)));
        given(identity.getAccounts(anyList())).willReturn(List.of(new AccountProfile(10L, null, "김대표", null, false, true, true)));
        order(5L, 100_000);
        order(6L, 50_000);
        order(7L, 30_000);
        // 청구서: 요청한 주문 중 이 달 대상(매출 > 0)만
        given(invoice.invoice(any(), eq(1L), eq(3L), eq(DEC), any())).willAnswer(inv -> {
            Set<Long> ids = inv.getArgument(4);
            List<InvoiceView.Order> lines = ids.stream().filter(sales::containsKey).filter(id -> sales.get(id) > 0)
                .map(id -> new InvoiceView.Order(id, "S-" + id, LocalDate.of(2026, 12, 1), null, null, null, List.of(),
                    0, null, sales.get(id), 0, sales.get(id))).toList();
            return new InvoiceView(DEC, "브랜드", null, null, lines, 0, 0, 0);
        });
        given(orderRepository.findAllByBrandIdAndIdIn(eq(1L), anyCollection())).willAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(1);
            return ids.stream().filter(orders::containsKey).map(orders::get).toList();
        });
        given(ledger.customerSales(1L, 3L)).willAnswer(inv -> sales.entrySet().stream()
            .map(e -> new LedgerEntry(null, 1L, 7L, e.getKey(), 3L, null, e.getValue(), null, NOW)).toList());
    }

    private void order(long id, long sale) {
        ShopOrder o = mock(ShopOrder.class);
        given(o.getId()).willReturn(id);
        given(o.getOrderNo()).willReturn("S-" + id);
        given(o.getOrderStatus()).willReturn(ShopCustomerOrderStatus.RECEIVED);
        given(orderRepository.findByIdAndBrandId(id, 1L)).willReturn(Optional.of(o));
        orders.put(id, o);
        sales.put(id, sale);
    }

    private void assertCode(Runnable call, ShopErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private EvidenceStatus status(long orderId) {
        return evidences.findByOrderId(1L, orderId).map(e -> e.getStatus()).orElse(EvidenceStatus.PENDING);
    }

    private StatementListView issue56() {
        return service.issue(PARTNER, 1L, 3L, DEC, List.of(5L, 6L), " 2026-77 ", "12월분");
    }

    @Test
    void 발행하면_명세표와_주문_증빙이_한번에_바뀐다() {
        StatementListView v = issue56();

        assertThat(v.statements()).hasSize(1);
        ShopStatement s = v.statements().getFirst().statement();
        assertThat(s.getStatementNo()).isEqualTo("ST-202612-0001");
        assertThat(s.getOrderCount()).isEqualTo(2);
        assertThat(s.getTotalAmount()).isEqualTo(150_000);
        assertThat(s.getExternalNo()).isEqualTo("2026-77");
        assertThat(s.getIssuedByName()).isEqualTo("김대표");
        assertThat(v.lockedOrders()).containsOnlyKeys(5L, 6L).containsValue("ST-202612-0001");
        assertThat(v.statements().getFirst().changed()).isFalse();
        assertThat(status(5L)).isEqualTo(EvidenceStatus.ISSUED);
        assertThat(status(6L)).isEqualTo(EvidenceStatus.ISSUED);
        assertThat(status(7L)).isEqualTo(EvidenceStatus.PENDING);
        EvidenceIssue i = issues.findAllByOrderId(1L, 5L).getFirst();
        assertThat(i.getType()).isEqualTo(EvidenceType.TRANSACTION_STATEMENT);
        assertThat(i.getInternalDocId()).isEqualTo("ST-202612-0001");
    }

    @Test
    void 이미_다른_명세표에_든_주문은_넣을_수_없다() {
        issue56();
        assertCode(() -> service.issue(PARTNER, 1L, 3L, DEC, List.of(6L, 7L), null, null),
            ShopErrorCode.STATEMENT_ORDER_DUPLICATE);
        assertThat(statements.rows).hasSize(1);
        assertThat(status(7L)).isEqualTo(EvidenceStatus.PENDING);
    }

    @Test
    void 이_달_대상이_아니거나_취소된_주문은_거절() {
        assertCode(() -> service.issue(PARTNER, 1L, 3L, DEC, List.of(5L, 99L), null, null),
            ShopErrorCode.STATEMENT_ORDER_NOT_ELIGIBLE);
        given(orders.get(6L).getOrderStatus()).willReturn(ShopCustomerOrderStatus.CANCELLED);
        assertCode(() -> service.issue(PARTNER, 1L, 3L, DEC, List.of(5L, 6L), null, null),
            ShopErrorCode.STATEMENT_ORDER_NOT_ELIGIBLE);
        assertCode(() -> service.issue(PARTNER, 1L, 3L, DEC, List.of(), null, null), ShopErrorCode.STATEMENT_INVALID);
        assertThat(statements.rows).isEmpty();
    }

    @Test
    void 명세표를_취소하면_주문이_풀리고_증빙이_미처리로_돌아가며_다시_발행할_수_있다() {
        StatementListView issued = issue56();
        Long id = issued.statements().getFirst().statement().getId();

        StatementListView v = service.voidStatement(PARTNER, 1L, id, "금액 정정");

        assertThat(v.statements().getFirst().statement().getStatus()).isEqualTo(StatementStatus.VOIDED);
        assertThat(v.statements().getFirst().statement().getVoidReason()).isEqualTo("금액 정정");
        assertThat(v.lockedOrders()).isEmpty();
        assertThat(status(5L)).isEqualTo(EvidenceStatus.PENDING);
        assertThat(issues.findAllByOrderId(1L, 5L).getFirst().isActive()).isFalse();

        StatementListView again = issue56();
        assertThat(again.statements().getFirst().statement().getStatementNo()).isEqualTo("ST-202612-0002");
        assertThat(again.lockedOrders()).containsValue("ST-202612-0002");
    }

    @Test
    void 이미_세금계산서를_발행한_주문은_명세표를_취소해도_발행완료로_남는다() {
        evidenceService.markIssued(PARTNER, 1L, 5L, EvidenceType.TAX_INVOICE, "T-1", null);
        Long id = issue56().statements().getFirst().statement().getId();
        assertThat(issues.findAllByOrderId(1L, 5L)).hasSize(2);

        service.voidStatement(PARTNER, 1L, id, "다시 묶기");

        assertThat(status(5L)).isEqualTo(EvidenceStatus.ISSUED);
        assertThat(status(6L)).isEqualTo(EvidenceStatus.PENDING);
        assertThat(issues.findAllByOrderId(1L, 5L).stream().filter(EvidenceIssue::isActive).map(EvidenceIssue::getType))
            .containsExactly(EvidenceType.TAX_INVOICE);
    }

    @Test
    void 명세표_취소는_대표_슈퍼만_사유_필수() {
        Long id = issue56().statements().getFirst().statement().getId();
        assertCode(() -> service.voidStatement(BRAND, 1L, id, "사유"), ShopErrorCode.STATEMENT_VOID_FORBIDDEN);
        assertCode(() -> service.voidStatement(PARTNER, 1L, id, "  "), ShopErrorCode.STATEMENT_INVALID);
        service.voidStatement(PARTNER, 1L, id, "사유");
        assertCode(() -> service.voidStatement(PARTNER, 1L, id, "사유"), ShopErrorCode.STATEMENT_STATE);
        assertThat(service.list(BRAND, 1L, 3L, DEC).canVoid()).isFalse();
    }

    @Test
    void 명세표에_든_주문은_주문_상세에서_개별로_되돌릴_수_없다() {
        Long id = issue56().statements().getFirst().statement().getId();
        assertThat(evidenceService.get(PARTNER, 1L, 5L).statementNo()).isEqualTo("ST-202612-0001");
        assertCode(() -> evidenceService.revert(PARTNER, 1L, 5L, "잘못"), ShopErrorCode.ORDER_EVIDENCE_IN_STATEMENT);

        service.voidStatement(PARTNER, 1L, id, "취소");
        assertThat(evidenceService.get(PARTNER, 1L, 5L).statementNo()).isNull();
    }

    @Test
    void 발행_뒤_취소_금액정정은_변경됨으로_보인다() {
        issue56();
        sales.put(5L, 120_000L);
        StatementListView v = service.list(PARTNER, 1L, 3L, DEC);
        assertThat(v.statements().getFirst().changed()).isTrue();
        StatementListView.Line line = v.statements().getFirst().lines().stream().filter(l -> l.orderId() == 5L).findFirst().orElseThrow();
        assertThat(line.saleAmount()).isEqualTo(100_000);
        assertThat(line.currentSale()).isEqualTo(120_000);

        sales.put(5L, 100_000L);
        given(orders.get(6L).getOrderStatus()).willReturn(ShopCustomerOrderStatus.CANCELLED);
        assertThat(service.list(PARTNER, 1L, 3L, DEC).statements().getFirst().changed()).isTrue();
    }

    @Test
    void 고객_전달상태는_발행과_별개로_표시하고_취소된_명세표는_바꾸지_않는다() {
        Long id = issue56().statements().getFirst().statement().getId();
        ShopStatement s = service.markDelivered(BRAND, 1L, id, true).statements().getFirst().statement();
        assertThat(s.getDeliveredAt()).isEqualTo(NOW);
        assertThat(s.getDeliveredByName()).isEqualTo("김대표");
        assertThat(s.getStatus()).isEqualTo(StatementStatus.ISSUED);
        assertThat(service.markDelivered(BRAND, 1L, id, false).statements().getFirst().statement().getDeliveredAt()).isNull();

        service.voidStatement(PARTNER, 1L, id, "취소");
        assertCode(() -> service.markDelivered(BRAND, 1L, id, true), ShopErrorCode.STATEMENT_STATE);
    }
}

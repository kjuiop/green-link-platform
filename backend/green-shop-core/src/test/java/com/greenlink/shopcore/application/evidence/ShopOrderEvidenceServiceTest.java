package com.greenlink.shopcore.application.evidence;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.evidence.service.ShopOrderEvidenceService;
import com.greenlink.shopcore.application.evidence.service.ShopOrderEvidenceWriter;
import com.greenlink.shopcore.application.evidence.usecase.ShopOrderEvidenceUseCase.EvidenceView;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.evidence.model.EvidenceIssue;
import com.greenlink.shopcore.domain.evidence.model.EvidenceStatus;
import com.greenlink.shopcore.domain.evidence.model.EvidenceType;
import com.greenlink.shopcore.domain.evidence.model.OrderEvidence;
import com.greenlink.shopcore.domain.evidence.port.EvidenceIssueRepository;
import com.greenlink.shopcore.domain.evidence.port.OrderEvidenceRepository;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 주문 증빙처리(#1200) — 허용·거부·정상 흐름 */
public class ShopOrderEvidenceServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 15, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);
    private static final ManagementActor BRAND = new ManagementActor(11L, 7L, ShopRole.BRAND_ADMIN);

    /** 저장소 흉내 — 주문당 1행, 같은 주문 두 번째 새 행은 유일 제약 위반 */
    public static class Evidences implements OrderEvidenceRepository {
        final Map<Long, OrderEvidence> rows = new HashMap<>();
        final AtomicLong ids = new AtomicLong();
        public Optional<OrderEvidence> findByOrderId(Long brandId, Long orderId) { return Optional.ofNullable(rows.get(orderId)); }
        public Map<Long, EvidenceStatus> statusesOf(Long brandId, Collection<Long> orderIds) {
            Map<Long, EvidenceStatus> m = new HashMap<>();
            orderIds.forEach(id -> { if (rows.containsKey(id)) m.put(id, rows.get(id).getStatus()); });
            return m;
        }
        public OrderEvidence save(OrderEvidence e) {
            if (e.getId() == null && rows.containsKey(e.getOrderId())) throw new DataIntegrityViolationException("uk");
            long version = e.getVersion() == null ? 0 : e.getVersion() + 1;
            OrderEvidence s = OrderEvidence.restore(e.getId() == null ? ids.incrementAndGet() : e.getId(), version,
                e.getBrandId(), e.getOrderId(), e.getStatus(), e.getChangedByAdminId(), e.getChangedByName(),
                e.getChangedAt(), e.getReason());
            rows.put(e.getOrderId(), s);
            return s;
        }
    }

    public static class Issues implements EvidenceIssueRepository {
        final List<EvidenceIssue> rows = new ArrayList<>();
        public List<EvidenceIssue> findAllByOrderId(Long brandId, Long orderId) {
            return rows.stream().filter(i -> i.getOrderId().equals(orderId)).toList().reversed();
        }
        public EvidenceIssue save(EvidenceIssue i) {
            if (i.getId() != null) return i;
            EvidenceIssue s = EvidenceIssue.restore((long) rows.size() + 1, i.getBrandId(), i.getOrderId(), i.getType(),
                i.getSource(), i.getInternalDocId(), i.getExternalNo(), i.getMemo(), i.getResult(), i.getIssuedAt(),
                i.getIssuedByAdminId(), i.getIssuedByName(), i.getRevokedAt(), i.getRevokedByName(), i.getRevokeReason());
            rows.add(s);
            return s;
        }
    }

    Evidences evidences = new Evidences();
    Issues issues = new Issues();
    ShopOrderRepository orders = mock(ShopOrderRepository.class);
    BrandAccessUseCase brandAccess = mock(BrandAccessUseCase.class);
    IdentityVerifier identity = mock(IdentityVerifier.class);
    AuditRecorder audit = mock(AuditRecorder.class);
    ShopOrder order = mock(ShopOrder.class);
    ShopOrderEvidenceService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderEvidenceService(brandAccess, orders, evidences, issues, identity,
            new ShopOrderEvidenceWriter(evidences, issues, audit), Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        given(order.getId()).willReturn(5L);
        given(order.getOrderNo()).willReturn("S-20261226-AAA111");
        given(order.getOrderStatus()).willReturn(ShopCustomerOrderStatus.RECEIVED);
        given(orders.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order));
        given(identity.getAccounts(anyList())).willReturn(List.of(new AccountProfile(10L, null, "김대표", null, false, true, true)));
    }

    private void assertCode(Runnable call, ShopErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private List<String> audits() {
        ArgumentCaptor<AuditEntry> c = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit, atLeastOnce()).record(c.capture());
        assertThat(c.getAllValues()).allMatch(e -> e.action() == AuditAction.ORDER_EVIDENCE);
        return c.getAllValues().stream().map(AuditEntry::summary).toList();
    }

    @Test
    void 처리_기록이_없으면_미처리() {
        EvidenceView v = service.get(BRAND, 1L, 5L);
        assertThat(v.evidence().getStatus()).isEqualTo(EvidenceStatus.PENDING);
        assertThat(v.issues()).isEmpty();
        assertThat(v.canRevert()).isFalse();
        assertThat(service.get(PARTNER, 1L, 5L).canRevert()).isTrue();
        verify(brandAccess, atLeastOnce()).requireAccess(11L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 발행완료는_처리자_일시_종류_번호_메모를_남기고_이력에_적는다() {
        EvidenceView v = service.markIssued(BRAND, 1L, 5L, EvidenceType.TAX_INVOICE, " 2026-001 ", "홈택스");
        assertThat(v.evidence().getStatus()).isEqualTo(EvidenceStatus.ISSUED);
        assertThat(v.evidence().getChangedByName()).isEqualTo("김대표");
        assertThat(v.evidence().getChangedAt()).isEqualTo(NOW);
        EvidenceIssue i = v.issues().get(0);
        assertThat(i.getType()).isEqualTo(EvidenceType.TAX_INVOICE);
        assertThat(i.getExternalNo()).isEqualTo("2026-001");
        assertThat(i.getMemo()).isEqualTo("홈택스");
        assertThat(i.getIssuedByName()).isEqualTo("김대표");
        assertThat(audits()).containsExactly("S-20261226-AAA111 증빙 발행완료 · 세금계산서 · 2026-001");
    }

    @Test
    void 발행_불필요는_발행_기록이_아니다() {
        EvidenceView v = service.markNotRequired(BRAND, 1L, 5L, "카드 결제");
        assertThat(v.evidence().getStatus()).isEqualTo(EvidenceStatus.NOT_REQUIRED);
        assertThat(v.evidence().getReason()).isEqualTo("카드 결제");
        assertThat(v.issues()).isEmpty();
    }

    @Test
    void 이미_발행완료면_다시_발행완료_불필요_모두_거절() {
        service.markIssued(BRAND, 1L, 5L, EvidenceType.CASH_RECEIPT, null, null);
        assertCode(() -> service.markIssued(BRAND, 1L, 5L, EvidenceType.CASH_RECEIPT, null, null),
            ShopErrorCode.ORDER_EVIDENCE_STATE);
        assertCode(() -> service.markNotRequired(BRAND, 1L, 5L, null), ShopErrorCode.ORDER_EVIDENCE_STATE);
        assertThat(issues.rows).hasSize(1);
    }

    @Test
    void 발행_불필요였다가_나중에_발행완료는_된다() {
        service.markNotRequired(BRAND, 1L, 5L, null);
        assertThat(service.markIssued(BRAND, 1L, 5L, EvidenceType.TAX_INVOICE, null, null).evidence().getStatus())
            .isEqualTo(EvidenceStatus.ISSUED);
    }

    @Test
    void 되돌리기는_대표_슈퍼만_사유_필수_발행_기록은_남기고_되돌림_표시() {
        service.markIssued(BRAND, 1L, 5L, EvidenceType.TAX_INVOICE, "2026-001", null);
        assertCode(() -> service.revert(BRAND, 1L, 5L, "잘못 누름"), ShopErrorCode.ORDER_EVIDENCE_REVERT_FORBIDDEN);
        assertCode(() -> service.revert(PARTNER, 1L, 5L, "  "), ShopErrorCode.ORDER_EVIDENCE_INVALID);

        EvidenceView v = service.revert(PARTNER, 1L, 5L, "잘못 누름");
        assertThat(v.evidence().getStatus()).isEqualTo(EvidenceStatus.PENDING);
        assertThat(v.evidence().getReason()).isEqualTo("잘못 누름");
        assertThat(v.issues()).hasSize(1);
        assertThat(v.issues().get(0).isActive()).isFalse();
        assertThat(v.issues().get(0).getRevokeReason()).isEqualTo("잘못 누름");
        assertThat(audits()).last().isEqualTo("S-20261226-AAA111 증빙 미처리로 되돌림(발행완료) · 잘못 누름");

        // 다시 발행하면 새 기록이 하나 더(예전 기록은 되돌림 표시 그대로)
        service.markIssued(BRAND, 1L, 5L, EvidenceType.TAX_INVOICE, "2026-002", null);
        assertThat(service.get(PARTNER, 1L, 5L).issues()).extracting(EvidenceIssue::getExternalNo, EvidenceIssue::isActive)
            .containsExactly(org.assertj.core.groups.Tuple.tuple("2026-002", true),
                org.assertj.core.groups.Tuple.tuple("2026-001", false));
    }

    @Test
    void 미처리를_되돌리면_거절() {
        assertCode(() -> service.revert(PARTNER, 1L, 5L, "사유"), ShopErrorCode.ORDER_EVIDENCE_STATE);
    }

    @Test
    void 취소_주문은_처리할_수_없고_이미_발행완료면_되돌리기만() {
        service.markIssued(BRAND, 1L, 5L, EvidenceType.TAX_INVOICE, null, null);
        given(order.getOrderStatus()).willReturn(ShopCustomerOrderStatus.CANCELLED);
        assertThat(service.get(PARTNER, 1L, 5L).cancelled()).isTrue();
        assertCode(() -> service.markNotRequired(BRAND, 1L, 5L, null), ShopErrorCode.ORDER_EVIDENCE_CANCELLED);
        assertThat(service.revert(PARTNER, 1L, 5L, "주문 취소").evidence().getStatus()).isEqualTo(EvidenceStatus.PENDING);
    }

    @Test
    void 입력_검증과_이름_조회_실패() {
        assertCode(() -> service.markIssued(BRAND, 1L, 5L, null, null, null), ShopErrorCode.ORDER_EVIDENCE_INVALID);
        assertCode(() -> service.markIssued(BRAND, 1L, 5L, EvidenceType.OTHER, "1".repeat(101), null),
            ShopErrorCode.ORDER_EVIDENCE_INVALID);
        assertThat(evidences.rows).isEmpty();
        given(identity.getAccounts(anyList())).willThrow(new RuntimeException("down"));
        assertThat(service.markIssued(BRAND, 1L, 5L, EvidenceType.OTHER, null, null).evidence().getChangedByName()).isNull();
    }

    @Test
    void 동시에_처음_처리하면_나중_사람은_이미_바뀌었어요() {
        evidences.rows.put(5L, OrderEvidence.pending(1L, 5L)); // 다른 사람이 먼저 만든 행(id 없음 → 새 행 저장 시 유일 제약)
        Evidences racing = new Evidences() {
            public Optional<OrderEvidence> findByOrderId(Long b, Long o) { return Optional.empty(); }
        };
        racing.rows.putAll(evidences.rows);
        ShopOrderEvidenceService s = new ShopOrderEvidenceService(brandAccess, orders, racing, issues, identity,
            new ShopOrderEvidenceWriter(racing, issues, audit), Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        assertCode(() -> s.markNotRequired(BRAND, 1L, 5L, null), ShopErrorCode.ORDER_EVIDENCE_STATE);
    }

    @Test
    void 목록용_상태는_처리한_주문만() {
        service.markIssued(BRAND, 1L, 5L, EvidenceType.OTHER, null, null);
        assertThat(service.statuses(1L, List.of(5L, 6L))).containsExactly(Map.entry(5L, EvidenceStatus.ISSUED));
        verify(audit, never()).recordAfterCommit(any());
    }
}

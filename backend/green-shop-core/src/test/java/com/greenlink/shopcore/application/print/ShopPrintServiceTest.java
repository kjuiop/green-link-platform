package com.greenlink.shopcore.application.print;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.print.dto.PrintRequestCommand;
import com.greenlink.shopcore.application.print.dto.PrintRequested;
import com.greenlink.shopcore.application.print.service.ShopPrintService;
import com.greenlink.shopcore.application.print.service.ShopPrintWriter;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.print.model.PrintDocType;
import com.greenlink.shopcore.domain.print.model.PrintLog;
import com.greenlink.shopcore.domain.print.model.PrintStatus;
import com.greenlink.shopcore.domain.print.port.PrintLogRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 출력 기록(#1125) — 재출력 사유, 원본 반영(T-027), 범위 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopPrintServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 15, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock IdentityVerifier identityVerifier;
    @Mock ShopOrderRepository orderRepository;
    @Mock PrintLogRepository printRepository;
    @Mock AuditRecorder audit;
    ShopPrintService service;
    ShopOrder order;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new ShopPrintService(brandAccess, identityVerifier,
            new ShopPrintWriter(orderRepository, printRepository, audit,
                org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)), printRepository, orderRepository, clock);
        order = received(3L);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order));
        given(orderRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(printRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(identityVerifier.getAccounts(any())).willThrow(new RuntimeException("down"));
    }

    private static ShopOrderDetails details() {
        return new ShopOrderDetails("한빛건설", "02-555-1234", "김현우", null, null, "3호실", NOW.plusDays(1),
            "한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", "장례식장", null, null, "FUNERAL", null);
    }

    private static ShopOrder received(long version) {
        return ShopOrder.restore(5L, version, "S-20261211-AAA111", 1L, 7L, ShopOrderStatus.NOT_DISPATCHED, details(),
                70000L, null, NOW.minusHours(1), List.of(ShopOrderItem.direct("근조 바구니", "대", 1, 70000)))
            .withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, "카드", null, null,
                PaymentTerms.MONTHLY, 0, null, "key-1"), null, NOW.minusHours(1), "김직원");
    }

    private static PrintRequestCommand cmd(String right, boolean apply, Long version, String reason) {
        return new PrintRequestCommand(PrintDocType.DELIVERY_RECEIPT, false, null, right, null, apply, version, reason);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 처음_출력은_사유_없이_요청으로_남고_보내지_않은_문구는_주문_값이다() {
        PrintRequested r = service.request(PARTNER, 1L, 5L, cmd(null, false, null, null));

        PrintLog p = r.print();
        assertThat(p.getStatus()).isEqualTo(PrintStatus.REQUESTED);
        assertThat(p.getRibbonLeft()).isEqualTo("한빛건설 임직원 일동");
        assertThat(p.getRibbonRight()).isEqualTo("삼가 고인의 명복을 빕니다");
        assertThat(p.getCardMessage()).isEqualTo("카드");
        assertThat(p.getRequestedByAdminId()).isEqualTo(10L);
        assertThat(p.getRequestedByName()).isNull(); // 이름 조회 실패해도 출력은 막지 않는다
        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
    }

    @Test
    void 이번_출력만_고친_문구는_주문을_바꾸지_않는다() {
        PrintRequested r = service.request(PARTNER, 1L, 5L, cmd("근조", false, null, null));

        assertThat(r.print().getRibbonRight()).isEqualTo("근조");
        assertThat(r.print().isAppliedToOrder()).isFalse();
        assertThat(order.getDetails().ribbonRight()).isEqualTo("삼가 고인의 명복을 빕니다");
        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 원본_반영을_고르면_주문을_고치고_감사_로그를_남긴다() {
        PrintRequested r = service.request(PARTNER, 1L, 5L, cmd("근조", true, 3L, null));

        assertThat(r.print().isAppliedToOrder()).isTrue();
        assertThat(order.getDetails().ribbonRight()).isEqualTo("근조");
        verify(orderRepository).save(order);
        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(captor.capture());
        assertThat(captor.getValue().summary()).contains("출력 중 문구 수정").contains("리본 오른쪽");
    }

    @Test
    void 원본_반영은_버전이_다르면_거부하고_기록도_남기지_않는다() {
        assertCode(() -> service.request(PARTNER, 1L, 5L, cmd("근조", true, 2L, null)), ShopErrorCode.ORDER_REVISE_CONFLICT);
        assertCode(() -> service.request(PARTNER, 1L, 5L, cmd("근조", true, null, null)), ShopErrorCode.ORDER_REVISE_CONFLICT);
        verify(printRepository, never()).save(any());
    }

    @Test
    void 저장_중_동시_수정은_충돌로_안내한다() {
        given(orderRepository.save(any())).willThrow(new OptimisticLockingFailureException("v"));
        assertCode(() -> service.request(PARTNER, 1L, 5L, cmd("근조", true, 3L, null)), ShopErrorCode.ORDER_REVISE_CONFLICT);
    }

    @Test
    void 발주된_주문은_원본_반영을_거부한다() {
        ShopOrder ordered = ShopOrder.restore(5L, 3L, "S-1", 1L, 7L, ShopOrderStatus.ORDERED, details(), 70000L, null,
            NOW, List.of(ShopOrderItem.direct("근조 바구니", "대", 1, 70000)));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(ordered));

        assertCode(() -> service.request(PARTNER, 1L, 5L, cmd("근조", true, 3L, null)), ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);
        // 이번 출력만은 된다
        assertThat(service.request(PARTNER, 1L, 5L, cmd("근조", false, null, null)).print().getRibbonRight()).isEqualTo("근조");
    }

    @Test
    void 인쇄_확인한_문서를_다시_출력하려면_사유가_필요하다() {
        given(printRepository.existsPrinted(1L, 5L, PrintDocType.DELIVERY_RECEIPT)).willReturn(true);

        assertCode(() -> service.request(PARTNER, 1L, 5L, cmd(null, false, null, "  ")),
            ShopErrorCode.PRINT_REPRINT_REASON_REQUIRED);
        assertThat(service.request(PARTNER, 1L, 5L, cmd(null, false, null, "잉크 번짐")).print().getReprintReason())
            .isEqualTo("잉크 번짐");
    }

    @Test
    void 문구가_길면_거부한다() {
        assertCode(() -> service.request(PARTNER, 1L, 5L, cmd("가".repeat(101), false, null, null)), ShopErrorCode.PRINT_INVALID);
    }

    @Test
    void 다른_브랜드_주문은_404() {
        given(orderRepository.findByIdAndBrandId(6L, 1L)).willReturn(Optional.empty());
        assertCode(() -> service.request(PARTNER, 1L, 6L, cmd(null, false, null, null)), ShopErrorCode.ORDER_MANAGE_NOT_FOUND);
        assertCode(() -> service.history(PARTNER, 1L, 6L), ShopErrorCode.ORDER_MANAGE_NOT_FOUND);
    }

    @Test
    void 인쇄_결과는_같은_주문의_기록만_정한다() {
        PrintLog p = PrintLog.request(1L, 5L, PrintDocType.DELIVERY_RECEIPT, 10L, null, NOW, null, false, null, null,
            null, false);
        given(printRepository.findByIdAndBrandId(9L, 1L)).willReturn(Optional.of(p));

        assertCode(() -> service.resolve(PARTNER, 1L, 6L, 9L, true), ShopErrorCode.PRINT_NOT_FOUND);
        assertThat(service.resolve(PARTNER, 1L, 5L, 9L, true).getStatus()).isEqualTo(PrintStatus.PRINTED);
    }

    @Test
    void 거래명세표는_원본_반영을_받지_않는다_1129() {
        PrintRequestCommand c = new PrintRequestCommand(PrintDocType.TRANSACTION_STATEMENT, false, null, "근조", null,
            true, 3L, null);
        assertCode(() -> service.request(PARTNER, 1L, 5L, c), ShopErrorCode.PRINT_INVALID);
        verify(printRepository, never()).save(any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 간이영수증은_문구를_기록하지_않고_금액_표시로_남는다_1129() {
        PrintRequested r = service.request(PARTNER, 1L, 5L, new PrintRequestCommand(PrintDocType.SIMPLE_RECEIPT, false,
            "왼쪽", "오른쪽", "카드", false, null, null));

        PrintLog p = r.print();
        assertThat(p.getDocType()).isEqualTo(PrintDocType.SIMPLE_RECEIPT);
        assertThat(p.getRibbonLeft()).isNull();
        assertThat(p.getRibbonRight()).isNull();
        assertThat(p.getCardMessage()).isNull();
        assertThat(p.isShowAmount()).isTrue();
        assertThat(p.isAppliedToOrder()).isFalse();
    }

    @Test
    void 재출력_사유는_문서_종류별로_따진다_1129() {
        given(printRepository.existsPrinted(1L, 5L, PrintDocType.DELIVERY_RECEIPT)).willReturn(true);
        given(printRepository.existsPrinted(1L, 5L, PrintDocType.TRANSACTION_STATEMENT)).willReturn(false);

        PrintRequested r = service.request(PARTNER, 1L, 5L, new PrintRequestCommand(PrintDocType.TRANSACTION_STATEMENT,
            false, null, null, null, false, null, null));
        assertThat(r.print().getStatus()).isEqualTo(PrintStatus.REQUESTED);
        assertCode(() -> service.request(PARTNER, 1L, 5L, cmd(null, false, null, null)),
            ShopErrorCode.PRINT_REPRINT_REASON_REQUIRED);
    }

    @Test
    void 취소된_주문은_거래명세표_출력도_기록하지_않는다_1129() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(received(3L).withIntake(
            order.getIntake(), com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus.CANCELLED, null, null)));

        assertCode(() -> service.request(PARTNER, 1L, 5L, new PrintRequestCommand(PrintDocType.TRANSACTION_STATEMENT,
            false, null, null, null, false, null, null)), ShopErrorCode.DOCUMENT_ORDER_CANCELLED);
        verify(printRepository, never()).save(any());
    }
}

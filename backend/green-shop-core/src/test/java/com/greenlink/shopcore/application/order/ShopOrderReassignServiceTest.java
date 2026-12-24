package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.VendorCandidate;
import com.greenlink.shopcore.application.order.service.ShopOrderProgressApplier;
import com.greenlink.shopcore.application.order.service.ShopOrderReassignService;
import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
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

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 거절 주문 재발주(#1072) — 허용·거부·정상 회귀 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopOrderReassignServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 14, 0);
    private static final ManagementActor PARTNER = new ManagementActor(10L, 7L, ShopRole.PARTNER_ADMIN);

    @Mock ShopOrderRepository orderRepository;
    @Mock OnurimOrderGateway gateway;
    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopPointLedger pointLedger;
    @Mock AuditRecorder audit;
    ShopOrderReassignService service;
    ShopOrder order;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new ShopOrderReassignService(orderRepository, gateway, brandAccess,
            new ShopOrderProgressApplier(orderRepository, pointLedger, clock, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)), audit, clock);
        order = ordered("서울", "강남구");
        order.applyProgress(new OnurimProgress("REJECTED", null, null, NOW.minusMinutes(5), "처음가게"));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order));
        given(orderRepository.findById(5L)).willReturn(Optional.of(order));
    }

    private static ShopOrder ordered(String sido, String sigungu) {
        BrandSaleSetting s = BrandSaleSetting.of(1L, 1L, 101L, 3L, 70000L, true, "처음가게", "근조화환", null, 0, null,
            53000, true, false, true, true, NOW);
        ShopOrder placed = ShopOrder.place(1L, 7L, "S-20261209-AAA111", new ShopOrderDetails("홍", "01012345678", "김",
            null, "주소", null, NOW.plusDays(1), null, null, "장례식장", sido, sigungu, "FUNERAL", null),
            List.of(ShopOrderItem.of(s, 1)), NOW.minusMinutes(30), 30);
        ShopOrder o = ShopOrder.restore(5L, 0L, placed.getOrderNo(), 1L, 7L, ShopOrderStatus.PAYMENT_PENDING,
            placed.getDetails(), placed.getTotalAmount(), placed.getExpiresAt(), placed.getCreatedAt(), placed.getItems());
        o.markPaid(NOW.minusMinutes(20));
        o.markOrdered(500L, "DF-500");
        return o;
    }

    private void assertCode(Runnable call, ShopErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 후보는_주문의_배송_지역을_온우림_표기로_바꿔_묻는다() {
        given(gateway.vendorCandidates("S-20261209-AAA111", "서울특별시", "강남구"))
            .willReturn(List.of(new VendorCandidate(11L, "새가게", 63000, 10000)));
        assertThat(service.candidates(PARTNER, 1L, 5L)).extracting(VendorCandidate::companyName).containsExactly("새가게");
        verify(brandAccess).requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
    }

    @Test
    void 다시_발주한_주문은_새_참조번호로_후보를_묻고_재발주한다() {
        order.withOnurimRef("S-20261209-AAA111-2");
        given(gateway.vendorCandidates("S-20261209-AAA111-2", "서울특별시", "강남구"))
            .willReturn(List.of(new VendorCandidate(11L, "새가게", 63000, 10000)));
        assertThat(service.candidates(PARTNER, 1L, 5L)).hasSize(1);
        service.reassign(PARTNER, 1L, 5L, 11L, 63000);
        verify(gateway).reassign("S-20261209-AAA111-2", 11L, 63000, "서울특별시", "강남구");
        verify(gateway).status("S-20261209-AAA111-2");
    }

    @Test
    void 재발주_금액을_원가로_저장한다() {
        service.reassign(PARTNER, 1L, 5L, 11L, 63000);

        assertThat(order.getOnurimAmount()).isEqualTo(63000);
        assertThat(order.getOnurimCost()).isEqualTo(63000);
        verify(orderRepository).save(order);
    }

    @Test
    void 세종은_시군구를_세종시로_보낸다() {
        ShopOrder sejong = ordered("세종", "조치원읍");
        sejong.applyProgress(new OnurimProgress("REJECTED", null, null, NOW.minusMinutes(5), "처음가게"));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(sejong));
        given(gateway.vendorCandidates("S-20261209-AAA111", "세종특별자치시", "세종시")).willReturn(List.of());

        assertThat(service.candidates(PARTNER, 1L, 5L)).isEmpty();
        service.reassign(PARTNER, 1L, 5L, 11L, 63000);

        verify(gateway).vendorCandidates("S-20261209-AAA111", "세종특별자치시", "세종시");
        verify(gateway).reassign("S-20261209-AAA111", 11L, 63000, "세종특별자치시", "세종시");
    }

    @Test
    void 재발주하면_진행_상태를_바로_반영하고_감사_로그를_남긴다() {
        given(gateway.status("S-20261209-AAA111"))
            .willReturn(Optional.of(new OnurimOrderGateway.Status("PENDING", null, null, "새가게")));

        service.reassign(PARTNER, 1L, 5L, 11L, 63000);

        verify(gateway).reassign("S-20261209-AAA111", 11L, 63000, "서울특별시", "강남구");
        assertThat(order.getProgress().status()).isEqualTo("PENDING");
        assertThat(order.getProgress().vendorName()).isEqualTo("새가게");
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).recordAfterCommit(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ORDER_REASSIGN_ONURIM);
        assertThat(entry.getValue().summary()).isEqualTo("S-20261209-AAA111 · 처음가게 → 새가게 · 온우림 결제 63,000원");
    }

    @Test
    void 상태_재조회가_실패해도_발주대기로_둔다() {
        given(gateway.status(any())).willThrow(new IllegalStateException("down"));
        service.reassign(PARTNER, 1L, 5L, 11L, 63000);
        assertThat(order.getProgress().status()).isEqualTo("PENDING");
    }

    @Test
    void 온우림_거절이_아닌_주문은_묻지도_않고_거부한다() {
        for (String s : List.of("PENDING", "ACCEPTED", "DELIVERED", "CANCELLED")) {
            order.applyProgress(new OnurimProgress(s, null, null, NOW));
            assertCode(() -> service.reassign(PARTNER, 1L, 5L, 11L, 63000), ShopErrorCode.ORDER_REASSIGN_NOT_REJECTED);
            assertCode(() -> service.candidates(PARTNER, 1L, 5L), ShopErrorCode.ORDER_REASSIGN_NOT_REJECTED);
        }
        verify(gateway, never()).reassign(any(), anyLong(), anyLong(), any(), any());
        verify(gateway, never()).vendorCandidates(any(), any(), any());
    }

    @Test
    void 브랜드_접근이_없으면_거부한다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED)).given(brandAccess)
            .requireAccess(10L, ShopRole.PARTNER_ADMIN, 7L, 1L);
        assertCode(() -> service.reassign(PARTNER, 1L, 5L, 11L, 63000), ShopErrorCode.BRAND_ACCESS_DENIED);
        verify(gateway, never()).reassign(any(), anyLong(), anyLong(), any(), any());
    }

    @Test
    void 온우림_오류는_안내로_바꾸고_상태는_그대로() {
        Object[][] cases = {{"POINT_001", ShopErrorCode.ORDER_REASSIGN_POINT},
            {"SHOPSVC_003", ShopErrorCode.ORDER_REASSIGN_PRICE_CHANGED},
            {"SHOPSVC_007", ShopErrorCode.ORDER_REASSIGN_VENDOR},
            {"SHOPSVC_006", ShopErrorCode.ORDER_REASSIGN_NOT_REJECTED},
            {null, ShopErrorCode.ORDER_REASSIGN_FAILED}};
        for (Object[] c : cases) {
            willThrow(new OnurimOrderException(false, (String) c[0], "x")).given(gateway)
                .reassign(any(), anyLong(), anyLong(), any(), any());
            assertCode(() -> service.reassign(PARTNER, 1L, 5L, 11L, 63000), (ShopErrorCode) c[1]);
        }
        assertThat(order.getProgress().status()).isEqualTo("REJECTED");
        verify(audit, never()).recordAfterCommit(any());
    }
}

package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.dto.OrderHistoryEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.service.ShopOrderStatusChangeService;
import com.greenlink.shopcore.application.order.service.ShopOrderStatusChangeWriter;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.audit.model.AuditLog;
import com.greenlink.shopcore.domain.audit.port.AuditLogRepository;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ShopOrderStatusChangeServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 9, 0);
    private static final ManagementActor ACTOR = new ManagementActor(10L, 7L, ShopRole.BRAND_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock ShopOrderRepository orderRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock IdentityVerifier identityVerifier;
    @Mock AuditRecorder audit;
    ShopOrderStatusChangeService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderStatusChangeService(brandAccess, new ShopOrderStatusChangeWriter(orderRepository, audit, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)),
            orderRepository, auditLogRepository, identityVerifier);
    }

    private static ShopOrder order(ShopOrderStatus status) {
        ShopOrderDetails d = new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "서울 종로구 1", null,
            NOW.plusDays(1), null, null, "서울대병원 장례식장", "서울", "종로구", "FUNERAL", null);
        return ShopOrder.restore(5L, 0L, "S-20261210-AAA111", 1L, 7L, status, d, 70000L, null, NOW.minusHours(1),
            List.of(ShopOrderItem.direct("근조 3단", null, 1, 70000L)));
    }

    @Test
    void 취소하면_저장하고_전후_상태와_사유를_감사_로그에_남긴다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        ShopOrder r = service.change(ACTOR, 1L, 5L, ShopOrderStatusChange.CANCEL, "  고객 변심 \n");

        assertThat(r.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.CANCELLED);
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ORDER_STATUS_CHANGE);
        assertThat(entry.getValue().summary()).isEqualTo("S-20261210-AAA111 접수 → 취소 · 고객 변심");
        verify(brandAccess).requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 1L);
    }

    @Test
    void 보류는_사유를_무시한다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);

        service.change(ACTOR, 1L, 5L, ShopOrderStatusChange.HOLD, "무시");

        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).isEqualTo("S-20261210-AAA111 접수 → 보류");
    }

    @Test
    void 취소_사유가_없거나_길면_주문을_읽지_않고_거부한다() {
        for (String reason : new String[]{null, "  ", "가".repeat(101)}) {
            assertThatThrownBy(() -> service.change(ACTOR, 1L, 5L, ShopOrderStatusChange.CANCEL, reason))
                .isInstanceOfSatisfying(ShopBusinessException.class,
                    e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_CANCEL_REASON_REQUIRED));
        }
        verifyNoInteractions(orderRepository, audit);
    }

    @Test
    void 규칙에_어긋나면_저장도_감사_로그도_없다() {
        ShopOrder o = order(ShopOrderStatus.ORDERED);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));

        assertThatThrownBy(() -> service.change(ACTOR, 1L, 5L, ShopOrderStatusChange.CANCEL, "사유"))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_CANCEL_DISPATCHED));
        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 다른_사람이_먼저_바꿔_버전이_충돌하면_다시_불러오라고_한다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willThrow(new OptimisticLockingFailureException("version"));

        assertThatThrownBy(() -> service.change(ACTOR, 1L, 5L, ShopOrderStatusChange.HOLD, null))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED));
    }

    @Test
    void 다른_브랜드면_거부하고_없는_주문은_찾을_수_없다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertThatThrownBy(() -> service.change(ACTOR, 2L, 5L, ShopOrderStatusChange.HOLD, null))
            .isInstanceOf(ShopBusinessException.class);
        assertThatThrownBy(() -> service.history(ACTOR, 2L, 5L)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(orderRepository, auditLogRepository);

        given(orderRepository.findByIdAndBrandId(9L, 1L)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.history(ACTOR, 1L, 9L)).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
    }

    @Test
    void 이력은_시간순으로_행위자_이름을_붙이고_이름_조회가_실패해도_보여준다() {
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(order(ShopOrderStatus.NOT_DISPATCHED)));
        List<AuditLog> logs = List.of(
            new AuditLog(1L, NOW.minusHours(1), 10L, ShopRole.BRAND_ADMIN, 7L, 1L, AuditAction.ORDER_CREATE, "ORDER", "5",
                "S-20261210-AAA111", null),
            new AuditLog(2L, NOW, null, null, 7L, 1L, AuditAction.ORDER_STATUS_CHANGE, "ORDER", "5", "접수 → 보류", null));
        given(auditLogRepository.findByTarget(1L, "ORDER", "5", 50)).willReturn(logs);
        given(identityVerifier.getAccounts(List.of(10L)))
            .willReturn(List.of(new AccountProfile(10L, "staff", "김직원", "회사", false, true, true)));

        List<OrderHistoryEntry> h = service.history(ACTOR, 1L, 5L);

        assertThat(h).extracting(OrderHistoryEntry::action)
            .containsExactly(AuditAction.ORDER_CREATE, AuditAction.ORDER_STATUS_CHANGE);
        assertThat(h.get(0).actorName()).isEqualTo("김직원");
        assertThat(h.get(1).actorName()).isNull();

        given(identityVerifier.getAccounts(List.of(10L))).willThrow(new IllegalStateException("down"));
        assertThat(service.history(ACTOR, 1L, 5L).get(0).actorName()).isNull();
    }
}

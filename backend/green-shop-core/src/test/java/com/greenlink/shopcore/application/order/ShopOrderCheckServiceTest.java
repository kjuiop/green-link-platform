package com.greenlink.shopcore.application.order;

import com.greenlink.shopcore.application.audit.dto.AuditEntry;
import com.greenlink.shopcore.application.audit.service.AuditRecorder;
import com.greenlink.shopcore.application.auth.dto.AccountProfile;
import com.greenlink.shopcore.application.auth.port.IdentityVerifier;
import com.greenlink.shopcore.application.brand.usecase.BrandAccessUseCase;
import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.order.service.ShopOrderCheckService;
import com.greenlink.shopcore.application.order.service.ShopOrderCheckWriter;
import com.greenlink.shopcore.domain.audit.model.AuditAction;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.port.ShopOrderRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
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
class ShopOrderCheckServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 9, 0);
    private static final ManagementActor ACTOR = new ManagementActor(10L, 7L, ShopRole.BRAND_ADMIN);

    @Mock BrandAccessUseCase brandAccess;
    @Mock IdentityVerifier identityVerifier;
    @Mock ShopOrderRepository orderRepository;
    @Mock AuditRecorder audit;
    ShopOrderCheckService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new ShopOrderCheckService(brandAccess, identityVerifier, new ShopOrderCheckWriter(orderRepository, audit, org.mockito.Mockito.mock(com.greenlink.shopcore.application.ledger.service.ShopLedgerRecorder.class)), clock);
    }

    /** AI flower 결제 완료 주문(restore 는 확인 전) */
    private static ShopOrder order(ShopOrderStatus status) {
        ShopOrderDetails d = new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "서울 종로구 1", null,
            NOW.plusDays(1), null, null, "서울대병원 장례식장", "서울", "종로구", "FUNERAL", null);
        return ShopOrder.restore(5L, 0L, "S-20261210-AAA111", 1L, 7L, status, d, 70000L, null, NOW.minusHours(1),
            List.of(ShopOrderItem.direct("근조 3단", null, 1, 70000L)));
    }

    @Test
    void 미확인_주문을_확인하면_확인자와_시각을_남기고_감사_로그를_쓴다() {
        ShopOrder o = order(ShopOrderStatus.PAID);
        assertThat(o.isUnchecked()).isTrue();
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);
        given(identityVerifier.getAccounts(List.of(10L)))
            .willReturn(List.of(new AccountProfile(10L, "staff", "김직원\n", "회사", false, true, true)));

        ShopOrder checked = service.check(ACTOR, 1L, 5L);

        assertThat(checked.isUnchecked()).isFalse();
        assertThat(checked.getCheckedAt()).isEqualTo(NOW);
        assertThat(checked.getCheckedByName()).isEqualTo("김직원");
        ArgumentCaptor<AuditEntry> entry = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().action()).isEqualTo(AuditAction.ORDER_CHECK);
        assertThat(entry.getValue().summary()).isEqualTo("S-20261210-AAA111 · 김직원");
    }

    @Test
    void 이미_확인된_주문은_그대로_두고_감사_로그도_쓰지_않는다() {
        ShopOrder o = order(ShopOrderStatus.ORDERED);
        o.check("먼저본사람", NOW.minusMinutes(5));
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));

        ShopOrder r = service.check(ACTOR, 1L, 5L);

        assertThat(r.getCheckedByName()).isEqualTo("먼저본사람");
        assertThat(r.getCheckedAt()).isEqualTo(NOW.minusMinutes(5));
        verify(orderRepository, never()).save(any());
        verify(audit, never()).record(any());
    }

    @Test
    void 결제_전이나_만료된_주문은_확인할_수_없다() {
        for (ShopOrderStatus s : new ShopOrderStatus[]{ShopOrderStatus.PAYMENT_PENDING, ShopOrderStatus.EXPIRED}) {
            ShopOrder o = order(s);
            assertThat(o.isUnchecked()).isFalse();
            given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
            assertThatThrownBy(() -> service.check(ACTOR, 1L, 5L)).isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_CHECK_NOT_ALLOWED));
        }
        verify(orderRepository, never()).save(any());
    }

    @Test
    void 확인자_이름_조회가_실패해도_확인한다() {
        ShopOrder o = order(ShopOrderStatus.PAID);
        given(orderRepository.findByIdAndBrandId(5L, 1L)).willReturn(Optional.of(o));
        given(orderRepository.save(o)).willReturn(o);
        given(identityVerifier.getAccounts(List.of(10L))).willThrow(new IllegalStateException("onurim down"));

        ShopOrder r = service.check(ACTOR, 1L, 5L);

        assertThat(r.isUnchecked()).isFalse();
        assertThat(r.getCheckedByName()).isNull();
    }

    @Test
    void 다른_브랜드_주문은_찾지_않고_다른_브랜드면_거부한다() {
        willThrow(new ShopBusinessException(ShopErrorCode.BRAND_ACCESS_DENIED))
            .given(brandAccess).requireAccess(10L, ShopRole.BRAND_ADMIN, 7L, 2L);
        assertThatThrownBy(() -> service.check(ACTOR, 2L, 5L)).isInstanceOf(ShopBusinessException.class);
        verifyNoInteractions(orderRepository, identityVerifier);

        given(orderRepository.findByIdAndBrandId(9L, 1L)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.check(ACTOR, 1L, 9L)).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_MANAGE_NOT_FOUND));
    }
}

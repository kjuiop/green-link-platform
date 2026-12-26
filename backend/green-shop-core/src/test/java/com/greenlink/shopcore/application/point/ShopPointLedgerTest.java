package com.greenlink.shopcore.application.point;

import com.greenlink.shopcore.application.point.service.ShopPointLedger;
import com.greenlink.shopcore.domain.customer.model.MemberAccount;
import com.greenlink.shopcore.domain.customer.model.MemberConsent;
import com.greenlink.shopcore.domain.customer.model.MemberProfile;
import com.greenlink.shopcore.domain.customer.model.ShopCustomer;
import com.greenlink.shopcore.domain.customer.model.ShopCustomerType;
import com.greenlink.shopcore.domain.customer.port.ShopCustomerRepository;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.point.model.PointPolicy;
import com.greenlink.shopcore.domain.point.model.PointTransaction;
import com.greenlink.shopcore.domain.point.model.PointTransactionType;
import com.greenlink.shopcore.domain.point.port.ShopPointRepository;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopPointLedgerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 10, 0);

    @Mock ShopPointRepository pointRepository;
    @Mock ShopCustomerRepository customerRepository;
    @Mock com.greenlink.shopcore.application.audit.service.AuditRecorder audit;

    ShopPointLedger ledger;
    ShopCustomer member;
    ShopCustomer guest;

    @BeforeEach
    void setUp() {
        ledger = new ShopPointLedger(pointRepository, customerRepository, audit);
        member = ShopCustomer.restore(30L, 1L, 7L, "01012345678", "김민수", ShopCustomerType.MEMBER, null, null, null,
            null, NOW.minusDays(10), null).withAccount(new MemberAccount("minsu01", "hash", MemberProfile.EMPTY,
            new MemberConsent("v1", "v1", NOW.minusDays(10), null, false, null), NOW.minusDays(10), 0, null));
        guest = ShopCustomer.restore(40L, 1L, 7L, "01098765432", "박", ShopCustomerType.GUEST, null, null, null,
            null, NOW.minusDays(1), null);
        given(customerRepository.findByIdAndBrandId(30L, 1L)).willReturn(Optional.of(member));
        given(customerRepository.findByIdAndBrandId(40L, 1L)).willReturn(Optional.of(guest));
        given(pointRepository.append(any())).willAnswer(inv -> inv.getArgument(0));
    }

    private static ShopOrder order(Long customerId, long amount) {
        ShopOrder o = mock(ShopOrder.class);
        given(o.getId()).willReturn(5L);
        given(o.getBrandId()).willReturn(1L);
        given(o.getCustomerId()).willReturn(customerId);
        given(o.getOrderNo()).willReturn("S-20261206-ABC234");
        given(o.getTotalAmount()).willReturn(amount);
        given(o.getStatus()).willReturn(ShopOrderStatus.ORDERED);
        given(o.getIntake()).willReturn(com.greenlink.shopcore.domain.order.model.ShopOrderIntake.aiFlower());
        return o;
    }

    @Test
    void 적립은_결제_금액의_5퍼센트이고_원_미만은_버린다() {
        assertThat(PointPolicy.earnFor(60_000)).isEqualTo(3_000);
        assertThat(PointPolicy.earnFor(59_999)).isEqualTo(2_999);
        assertThat(PointPolicy.earnFor(19)).isZero();
        assertThat(PointPolicy.earnFor(0)).isZero();
    }

    @Test
    void 회원_주문이_배송_완료되면_적립하고_거래를_남긴다() {
        given(pointRepository.increase(30L, 3_000)).willReturn(4_200L);

        ledger.earnForDelivery(order(30L, 60_000), NOW);

        ArgumentCaptor<PointTransaction> tx = ArgumentCaptor.forClass(PointTransaction.class);
        verify(pointRepository).append(tx.capture());
        assertThat(tx.getValue().type()).isEqualTo(PointTransactionType.EARN);
        assertThat(tx.getValue().amount()).isEqualTo(3_000);
        assertThat(tx.getValue().balanceAfter()).isEqualTo(4_200);
        assertThat(tx.getValue().orderId()).isEqualTo(5L);
        assertThat(tx.getValue().orderNo()).isEqualTo("S-20261206-ABC234");
        assertThat(tx.getValue().customerId()).isEqualTo(30L);
    }

    @Test
    void 비회원_고객없음_0원_이미_적립한_주문은_적립하지_않는다() {
        ledger.earnForDelivery(order(40L, 60_000), NOW);
        ledger.earnForDelivery(order(null, 60_000), NOW);
        ledger.earnForDelivery(order(30L, 10), NOW);
        given(pointRepository.existsEarn(5L)).willReturn(true);
        ledger.earnForDelivery(order(30L, 60_000), NOW);

        verify(pointRepository, never()).increase(any(), anyLong());
        verify(pointRepository, never()).append(any());
    }

    @Test
    void 직원_접수_주문은_배송_완료_5퍼센트_적립을_하지_않는다() {
        ShopOrder staff = order(30L, 60_000);
        ShopOrderIntake intake = mock(ShopOrderIntake.class);
        given(intake.channel()).willReturn(com.greenlink.shopcore.domain.order.model.OrderChannel.PHONE);
        given(staff.getIntake()).willReturn(intake);

        ledger.earnForDelivery(staff, NOW);

        verify(pointRepository, never()).append(any());
    }

    @Test
    void 탈퇴하면_잔액을_모두_소멸_기록한다() {
        given(pointRepository.balanceOf(30L)).willReturn(4_200L);
        given(pointRepository.decrease(30L, 4_200)).willReturn(OptionalLong.of(0));

        ledger.expireAll(member, "회원 탈퇴", NOW);

        ArgumentCaptor<PointTransaction> tx = ArgumentCaptor.forClass(PointTransaction.class);
        verify(pointRepository).append(tx.capture());
        assertThat(tx.getValue().type()).isEqualTo(PointTransactionType.EXPIRE);
        assertThat(tx.getValue().amount()).isEqualTo(-4_200);
        assertThat(tx.getValue().balanceAfter()).isZero();
        assertThat(tx.getValue().reason()).isEqualTo("회원 탈퇴");
    }

    @Test
    void 잔액이_없으면_소멸_기록을_남기지_않는다() {
        given(pointRepository.balanceOf(30L)).willReturn(0L);

        ledger.expireAll(member, "회원 탈퇴", NOW);

        verify(pointRepository, never()).decrease(any(), anyLong());
        verify(pointRepository, never()).append(any());
    }

    @Test
    void 소멸_중_잔액이_바뀌면_다시_읽어_남은_만큼_소멸한다() {
        given(pointRepository.balanceOf(30L)).willReturn(4_200L, 1_000L);
        given(pointRepository.decrease(30L, 4_200)).willReturn(OptionalLong.empty());
        given(pointRepository.decrease(30L, 1_000)).willReturn(OptionalLong.of(0));

        ledger.expireAll(member, "회원 탈퇴", NOW);

        ArgumentCaptor<PointTransaction> tx = ArgumentCaptor.forClass(PointTransaction.class);
        verify(pointRepository).append(tx.capture());
        assertThat(tx.getValue().amount()).isEqualTo(-1_000);
    }

    @Test
    void 관리자_지급_차감은_처리자와_사유를_남긴다() {
        given(pointRepository.increase(30L, 500)).willReturn(1_500L);
        given(pointRepository.decrease(30L, 300)).willReturn(OptionalLong.of(1_200));

        PointTransaction give = ledger.adjust(member, 500, "  배송 지연 보상 ", 6L, "관리자", 7L, NOW);
        PointTransaction take = ledger.adjust(member, -300, "잘못 지급", 6L, "관리자", 7L, NOW);

        assertThat(give.type()).isEqualTo(PointTransactionType.ADJUST);
        assertThat(give.amount()).isEqualTo(500);
        assertThat(give.balanceAfter()).isEqualTo(1_500);
        assertThat(give.reason()).isEqualTo("배송 지연 보상");
        assertThat(give.adminId()).isEqualTo(6L);
        assertThat(give.adminName()).isEqualTo("관리자");
        assertThat(take.amount()).isEqualTo(-300);
        assertThat(take.balanceAfter()).isEqualTo(1_200);
    }

    @Test
    void 잔액보다_많이_차감하면_거부한다() {
        given(pointRepository.decrease(30L, 9_999)).willReturn(OptionalLong.empty());

        assertThatThrownBy(() -> ledger.adjust(member, -9_999, "차감", 6L, "관리자", 7L, NOW))
            .extracting("errorCode").isEqualTo(ShopErrorCode.POINT_INSUFFICIENT);
        verify(pointRepository, never()).append(any());
    }

    @Test
    void 금액_0_사유_없음_조정은_거부한다() {
        for (Object[] c : List.of(new Object[] {member, 0L, "사유"}, new Object[] {member, 100L, "  "},
            new Object[] {member, 100L, "가".repeat(201)})) {
            assertThatThrownBy(() -> ledger.adjust((ShopCustomer) c[0], (long) c[1], (String) c[2], 6L, "관리자", 7L, NOW))
                .extracting("errorCode").isEqualTo(ShopErrorCode.POINT_ADJUST_INVALID);
        }
        verify(pointRepository, never()).increase(any(), anyLong());
        verify(audit, never()).record(any());
    }

    @Test
    void 비회원_직원_등록_고객도_지급하고_감사_로그를_남긴다() {
        given(pointRepository.increase(40L, 1_000)).willReturn(1_000L);

        PointTransaction give = ledger.adjust(guest, 1_000, "개업 축하", 6L, "관리자", 7L, NOW);

        assertThat(give.amount()).isEqualTo(1_000);
        assertThat(give.customerId()).isEqualTo(40L);
        ArgumentCaptor<com.greenlink.shopcore.application.audit.dto.AuditEntry> entry =
            ArgumentCaptor.forClass(com.greenlink.shopcore.application.audit.dto.AuditEntry.class);
        verify(audit).record(entry.capture());
        assertThat(entry.getValue().summary()).isEqualTo("포인트 지급 1000P (잔액 1000P) · 개업 축하");
        assertThat(entry.getValue().targetId()).isEqualTo(40L);
    }

    @Test
    void 비회원을_합치면_거래와_잔액을_회원으로_옮긴다() {
        given(pointRepository.balanceOf(40L)).willReturn(200L);
        given(pointRepository.decrease(40L, 200)).willReturn(OptionalLong.of(0));

        ledger.mergeGuest(1L, 40L, 30L);

        verify(pointRepository).moveTransactions(1L, 40L, 30L);
        verify(pointRepository).increase(30L, 200);
    }
}

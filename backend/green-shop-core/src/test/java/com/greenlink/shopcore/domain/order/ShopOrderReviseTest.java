package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 직원 접수 주문 수정(#1093) */
class ShopOrderReviseTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);
    private static final LocalDateTime DELIVERY = LocalDateTime.of(2026, 12, 10, 10, 0);

    private static ShopOrderDetails details(String ribbonRight, LocalDateTime deliveryAt, String phone) {
        return new ShopOrderDetails("한빛건설", phone, "김현우 상주", null, null, "3호실", deliveryAt,
            "한빛건설 임직원 일동", ribbonRight, "서울성모병원 장례식장", null, null, "FUNERAL", "배송 전 연락");
    }

    private static ShopOrderDetails details() {
        return details("삼가 고인의 명복을 빕니다", DELIVERY, "02-555-1234");
    }

    private static ShopOrderIntake intake(long adjustment, String internalMemo) {
        return new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, "카드", "꽃집에 전할 말", internalMemo,
            PaymentTerms.MONTHLY, adjustment, adjustment == 0 ? null : "단골 할인", "key-1");
    }

    /** 화면이 보내는 수정 값 — 담당자·멱등키는 비어 온다 */
    private static ShopOrderIntake edit(long adjustment, String internalMemo) {
        return new ShopOrderIntake(OrderChannel.PHONE, null, null, null, "카드", "꽃집에 전할 말", internalMemo,
            PaymentTerms.MONTHLY, adjustment, adjustment == 0 ? null : "단골 할인", null);
    }

    private static List<ShopOrderItem> items(long price) {
        return List.of(ShopOrderItem.direct("근조 바구니", "대", 1, price));
    }

    private static ShopOrder received() {
        return ShopOrder.receive(1L, 7L, "S-20261209-AAA111", details(), items(70000), intake(0, "월말 청구"), NOW);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 배송일_리본_상품을_바꾸면_합계를_다시_계산하고_바뀐_항목을_돌려준다() {
        ShopOrder o = received();

        List<String> changes = o.revise(details("근조", DELIVERY.plusHours(4), "02-555-1234"), items(90000),
            edit(-5000, "월말 청구"), NOW);

        assertThat(changes).containsExactly("배송일 12-10 10:00→12-10 14:00", "리본 오른쪽", "상품", "조정",
            "합계 70,000원→85,000원");
        assertThat(o.getTotalAmount()).isEqualTo(85000);
        assertThat(o.getDetails().ribbonRight()).isEqualTo("근조");
        assertThat(o.getItems().get(0).getUnitPrice()).isEqualTo(90000);
        assertThat(o.isRevised()).isTrue();
    }

    @Test
    void 접수_담당자_멱등키_확인_여부_주문번호_상태는_그대로다() {
        ShopOrder o = received();
        LocalDateTime checkedAt = o.getCheckedAt();

        o.revise(details(), items(70000), edit(0, "다른 메모"), NOW.plusHours(1));

        assertThat(o.getIntake().receivedByAdminId()).isEqualTo(10L);
        assertThat(o.getIntake().receivedByName()).isEqualTo("김직원");
        assertThat(o.getIntake().idempotencyKey()).isEqualTo("key-1");
        assertThat(o.getIntake().internalMemo()).isEqualTo("다른 메모");
        assertThat(o.getCheckedAt()).isEqualTo(checkedAt);
        assertThat(o.getOrderNo()).isEqualTo("S-20261209-AAA111");
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
    }

    @Test
    void 아무것도_안_바뀌면_빈_목록이고_수정_표시도_없다() {
        ShopOrder o = received();
        assertThat(o.revise(details(), items(70000), edit(0, "월말 청구"), NOW)).isEmpty();
        assertThat(o.isRevised()).isFalse();
    }

    @Test
    void 연락처는_뒤_4자리만_남기고_긴_값은_항목명만_남긴다() {
        ShopOrder o = received();
        List<String> changes = o.revise(details("삼가 고인의 명복을 빕니다", DELIVERY, "010-1234-5678"), items(70000),
            edit(0, "아주 긴 내부 메모"), NOW);
        assertThat(changes).containsExactly("주문자 연락처 …1234→…5678", "내부 메모");
    }

    @Test
    void 지난_배송일이어도_배송일을_그대로_두면_고칠_수_있고_바꾸면_오늘_이후만() {
        ShopOrder o = received();
        LocalDateTime later = NOW.plusDays(3);
        o.revise(details(), items(70000), edit(0, "메모만 수정"), later);
        assertThat(o.getIntake().internalMemo()).isEqualTo("메모만 수정");

        assertCode(() -> o.revise(details("x", DELIVERY.plusHours(1), "02-555-1234"), items(70000),
            edit(0, "메모만 수정"), later), ShopErrorCode.ORDER_INTAKE_DELIVERY_AT_INVALID);
    }

    @Test
    void 보류_주문은_고칠_수_있다() {
        ShopOrder o = received();
        o.changeStatus(ShopOrderStatusChange.HOLD);
        assertThat(o.revise(details(), items(80000), edit(0, "월말 청구"), NOW)).contains("상품");
    }

    @Test
    void 완료_취소_주문과_발주된_주문_AI_flower_주문은_고칠_수_없다() {
        ShopOrder completed = received();
        completed.changeStatus(ShopOrderStatusChange.COMPLETE);
        assertCode(() -> completed.revise(details(), items(80000), edit(0, null), NOW), ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);

        ShopOrder cancelled = received();
        cancelled.changeStatus(ShopOrderStatusChange.CANCEL);
        assertCode(() -> cancelled.revise(details(), items(80000), edit(0, null), NOW), ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);

        for (ShopOrderStatus s : new ShopOrderStatus[]{ShopOrderStatus.ORDERED, ShopOrderStatus.PAID,
            ShopOrderStatus.PAYMENT_PENDING, ShopOrderStatus.ORDER_FAILED, ShopOrderStatus.EXPIRED}) {
            ShopOrder o = ShopOrder.restore(5L, 0L, "S-1", 1L, 7L, s, details(), 70000L, null, NOW, items(70000));
            assertThat(o.isRevisable()).isFalse();
            assertCode(() -> o.revise(details(), items(80000), edit(0, null), NOW), ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);
        }
    }

    @Test
    void 검증은_접수와_같다() {
        ShopOrder o = received();
        assertCode(() -> o.revise(details(), List.of(), edit(0, null), NOW), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> o.revise(details(), items(1000), edit(-5000, null), NOW), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> o.revise(new ShopOrderDetails(" ", "0255551234", "김현우", null, null, null, DELIVERY, null, null,
            "장례식장", null, null, null, null), items(70000), edit(0, null), NOW), ShopErrorCode.ORDER_INTAKE_INVALID);
        assertThat(o.getTotalAmount()).isEqualTo(70000);
    }

    private static ShopOrderIntake editTerms(PaymentTerms terms) {
        return new ShopOrderIntake(OrderChannel.PHONE, null, null, null, "카드", "꽃집에 전할 말", "월말 청구", terms, 0,
            null, null);
    }

    /** #1138 이전에 저장된 즉시결제 주문(복원) */
    private static ShopOrder legacyImmediate() {
        ShopOrder o = received();
        return o.withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, "카드", "꽃집에 전할 말",
            "월말 청구", PaymentTerms.IMMEDIATE, 0, null, "key-1"), o.getOrderStatus(), null, null);
    }

    @Test
    void 이전_결제조건_주문은_그_값_그대로_다른_항목을_고칠_수_있다() {
        ShopOrder o = legacyImmediate();

        List<String> changes = o.revise(details(), items(80000), editTerms(PaymentTerms.IMMEDIATE), NOW);

        assertThat(changes).contains("상품").doesNotContain("결제 조건");
        assertThat(o.getIntake().paymentTerms()).isEqualTo(PaymentTerms.IMMEDIATE);
    }

    @Test
    void 이전_결제조건_주문을_새_6종으로_바꿀_수_있지만_다른_이전_값으로는_못_바꾼다() {
        ShopOrder o = legacyImmediate();
        assertCode(() -> o.revise(details(), items(70000), editTerms(PaymentTerms.OTHER), NOW),
            ShopErrorCode.ORDER_INTAKE_INVALID);

        o.revise(details(), items(70000), editTerms(PaymentTerms.TAX_INVOICE), NOW);
        assertThat(o.getIntake().paymentTerms()).isEqualTo(PaymentTerms.TAX_INVOICE);
    }

    @Test
    void 새_결제조건_주문을_이전_값으로_바꿀_수_없다() {
        ShopOrder o = received();

        assertCode(() -> o.revise(details(), items(70000), editTerms(PaymentTerms.IMMEDIATE), NOW),
            ShopErrorCode.ORDER_INTAKE_INVALID);
        assertThat(o.getIntake().paymentTerms()).isEqualTo(PaymentTerms.MONTHLY);
    }
}

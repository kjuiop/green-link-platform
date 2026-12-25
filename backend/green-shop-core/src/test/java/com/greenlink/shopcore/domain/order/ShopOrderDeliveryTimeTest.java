package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.customer.model.CashReceiptType;
import com.greenlink.shopcore.domain.order.model.DeliveryTimeType;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 배송시간 형식(온우림 기준)·주문 현금영수증(#1152) */
class ShopOrderDeliveryTimeTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);
    private static final LocalDateTime TOMORROW_10 = LocalDateTime.of(2026, 12, 10, 10, 0);

    private static ShopOrderDetails details(String eventKind, LocalDateTime deliveryAt) {
        return new ShopOrderDetails("한빛건설", "0255551234", "김현우", null, null, null, deliveryAt, null, null,
            "서울성모병원 장례식장", null, null, eventKind, null);
    }

    private static ShopOrderIntake intake(DeliveryTimeType type, String custom) {
        return intake(type, custom, PaymentTerms.MONTHLY, null, null);
    }

    private static ShopOrderIntake intake(DeliveryTimeType type, String custom, PaymentTerms terms,
                                          CashReceiptType receiptType, String receiptNumber) {
        return new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, null, null, null, terms, 0, null, null,
            type, custom, receiptType, receiptNumber);
    }

    private static ShopOrder receive(String eventKind, LocalDateTime at, ShopOrderIntake in) {
        return ShopOrder.receive(1L, 7L, "S-1", details(eventKind, at), List.of(ShopOrderItem.direct("근조 3단", null, 1, 70000)),
            in, NOW);
    }

    private static List<String> revise(ShopOrder o, String eventKind, LocalDateTime at, ShopOrderIntake in, LocalDateTime now) {
        return o.revise(details(eventKind, at), List.of(ShopOrderItem.direct("근조 3단", null, 1, 70000)), in, now);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    // ── 배송시간 형식: 허용 ──

    @Test
    void 형식이_없으면_까지로_저장하고_시각과_행사시각은_그대로() {
        ShopOrder o = receive("FUNERAL", TOMORROW_10, intake(null, null));

        assertThat(o.getIntake().deliveryTimeType()).isEqualTo(DeliveryTimeType.BY);
        assertThat(o.getDetails().deliveryAt()).isEqualTo(TOMORROW_10);
        assertThat(o.getIntake().eventAt()).isNull();
    }

    @Test
    void 예식과_행사는_입력_시각을_행사_시각으로도_보존한다() {
        assertThat(receive("WEDDING", TOMORROW_10, intake(DeliveryTimeType.CEREMONY, null)).getIntake().eventAt())
            .isEqualTo(TOMORROW_10);
        assertThat(receive("OTHER", TOMORROW_10, intake(DeliveryTimeType.EVENT, null)).getIntake().eventAt())
            .isEqualTo(TOMORROW_10);
    }

    @Test
    void 시각_없는_형식은_배송일_0시로_저장한다() {
        ShopOrder within = receive("FUNERAL", TOMORROW_10, intake(DeliveryTimeType.WITHIN_3H, "무시"));
        ShopOrder custom = receive("FUNERAL", TOMORROW_10, intake(DeliveryTimeType.CUSTOM, "  오후 3시 전 도착 "));

        assertThat(within.getDetails().deliveryAt()).isEqualTo(TOMORROW_10.toLocalDate().atStartOfDay());
        assertThat(within.getIntake().deliveryTimeCustom()).isNull();
        assertThat(custom.getDetails().deliveryAt()).isEqualTo(TOMORROW_10.toLocalDate().atStartOfDay());
        assertThat(custom.getIntake().deliveryTimeCustom()).isEqualTo("오후 3시 전 도착");
    }

    @Test
    void 직접입력이_아니면_문구를_버린다() {
        assertThat(receive("FUNERAL", TOMORROW_10, intake(DeliveryTimeType.BY, "오후 3시")).getIntake().deliveryTimeCustom())
            .isNull();
    }

    @Test
    void 결혼식은_시각_있는_형식이면_받는다() {
        assertThat(receive("WEDDING", TOMORROW_10, intake(DeliveryTimeType.BY, null)).getIntake().deliveryTimeType())
            .isEqualTo(DeliveryTimeType.BY);
    }

    // ── 배송시간 형식: 거부 ──

    @Test
    void 직접입력인데_문구가_없거나_100자를_넘으면_거절한다() {
        assertCode(() -> receive("FUNERAL", TOMORROW_10, intake(DeliveryTimeType.CUSTOM, "  ")),
            ShopErrorCode.ORDER_INTAKE_INVALID);
        assertCode(() -> receive("FUNERAL", TOMORROW_10, intake(DeliveryTimeType.CUSTOM, "가".repeat(101))),
            ShopErrorCode.ORDER_INTAKE_INVALID);
    }

    @Test
    void 결혼식은_3시간이내와_직접입력을_거절한다() {
        assertCode(() -> receive("WEDDING", TOMORROW_10, intake(DeliveryTimeType.WITHIN_3H, null)),
            ShopErrorCode.ORDER_INTAKE_WEDDING_TIME_REQUIRED);
        assertCode(() -> receive("WEDDING", TOMORROW_10, intake(DeliveryTimeType.CUSTOM, "식 전")),
            ShopErrorCode.ORDER_INTAKE_WEDDING_TIME_REQUIRED);
    }

    // ── 수정 ──

    @Test
    void 시각_없는_형식의_지난_주문도_날짜를_그대로_두면_수정된다() {
        ShopOrder o = receive("FUNERAL", TOMORROW_10, intake(DeliveryTimeType.WITHIN_3H, null));

        // 사흘 뒤 수정 — 화면이 보낸 시각과 관계없이 0시로 맞춰 원래 배송일과 같다
        List<String> changes = revise(o, "FUNERAL", TOMORROW_10.withHour(9),
            intake(DeliveryTimeType.WITHIN_3H, null, PaymentTerms.TRANSFER, null, null), NOW.plusDays(3));

        assertThat(changes).containsExactly("결제 조건 MONTHLY→TRANSFER");
    }

    @Test
    void 형식을_바꾸면_이력에_남기고_예식에서_벗어나면_행사시각을_지운다() {
        ShopOrder o = receive("OTHER", TOMORROW_10, intake(DeliveryTimeType.CEREMONY, null));

        List<String> changes = revise(o, "OTHER", TOMORROW_10, intake(DeliveryTimeType.BY, null), NOW);

        assertThat(changes).containsExactly("배송시간 예식→까지", "예식 시각");
        assertThat(o.getIntake().eventAt()).isNull();
    }

    @Test
    void 예전_결혼식_예식_일시는_다른_항목을_고쳐도_그대로_둔다() {
        LocalDateTime legacyEventAt = TOMORROW_10.plusHours(2);
        ShopOrder o = ShopOrder.restore(5L, 0L, "S-1", 1L, 7L, com.greenlink.shopcore.domain.order.model.ShopOrderStatus.NOT_DISPATCHED,
            details("WEDDING", TOMORROW_10), 70000L, null, NOW, List.of(ShopOrderItem.direct("근조 3단", null, 1, 70000)));
        o.withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", legacyEventAt, null, null, null,
                PaymentTerms.MONTHLY, 0, null, null),
            com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus.RECEIVED, NOW, "김직원");

        List<String> changes = revise(o, "WEDDING", TOMORROW_10, intake(null, null, PaymentTerms.TRANSFER, null, null), NOW);

        assertThat(changes).containsExactly("결제 조건 MONTHLY→TRANSFER");
        assertThat(o.getIntake().eventAt()).isEqualTo(legacyEventAt);
    }

    // ── 현금영수증 ──

    @Test
    void 현금영수증은_구분과_번호를_숫자로_저장한다() {
        ShopOrder income = receive("FUNERAL", TOMORROW_10,
            intake(null, null, PaymentTerms.CASH_RECEIPT, CashReceiptType.INCOME_DEDUCTION, "010-1234-5678"));
        ShopOrder expense = receive("FUNERAL", TOMORROW_10,
            intake(null, null, PaymentTerms.CASH_RECEIPT, CashReceiptType.EXPENSE_PROOF, "123-45-67890"));

        assertThat(income.getIntake().cashReceiptType()).isEqualTo(CashReceiptType.INCOME_DEDUCTION);
        assertThat(income.getIntake().cashReceiptNumber()).isEqualTo("01012345678");
        assertThat(expense.getIntake().cashReceiptNumber()).isEqualTo("1234567890");
    }

    @Test
    void 현금영수증은_구분만_있거나_둘_다_없어도_받는다() {
        assertThat(receive("FUNERAL", TOMORROW_10, intake(null, null, PaymentTerms.CASH_RECEIPT,
            CashReceiptType.INCOME_DEDUCTION, null)).getIntake().cashReceiptNumber()).isNull();
        assertThat(receive("FUNERAL", TOMORROW_10, intake(null, null, PaymentTerms.CASH_RECEIPT, null, null))
            .getIntake().cashReceiptType()).isNull();
    }

    @Test
    void 현금영수증이_아니면_구분과_번호를_버린다() {
        ShopOrder o = receive("FUNERAL", TOMORROW_10,
            intake(null, null, PaymentTerms.TRANSFER, CashReceiptType.INCOME_DEDUCTION, "01012345678"));

        assertThat(o.getIntake().cashReceiptType()).isNull();
        assertThat(o.getIntake().cashReceiptNumber()).isNull();
    }

    @Test
    void 현금영수증_번호가_구분과_맞지_않거나_구분이_없으면_거절한다() {
        assertCode(() -> receive("FUNERAL", TOMORROW_10,
            intake(null, null, PaymentTerms.CASH_RECEIPT, CashReceiptType.INCOME_DEDUCTION, "1234567890")),
            ShopErrorCode.ORDER_INTAKE_INVALID);
        assertCode(() -> receive("FUNERAL", TOMORROW_10,
            intake(null, null, PaymentTerms.CASH_RECEIPT, CashReceiptType.EXPENSE_PROOF, "01012345678")),
            ShopErrorCode.ORDER_INTAKE_INVALID);
        assertCode(() -> receive("FUNERAL", TOMORROW_10,
            intake(null, null, PaymentTerms.CASH_RECEIPT, null, "01012345678")),
            ShopErrorCode.ORDER_INTAKE_INVALID);
    }
}

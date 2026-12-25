package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 직원 주문 접수(#1079) — 저장 규칙과 고객 주문 상태 자동 전이 */
class ShopOrderReceiveTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);

    private static BrandSaleSetting setting(long id, long vendor, Long salePrice) {
        return BrandSaleSetting.of(id, 1L, 100 + id, vendor, salePrice, false, "가게" + vendor, "상품" + id,
            null, 0, null, 50000, true, false, true, true, NOW);
    }

    private static ShopOrderDetails details(String phone, String placeName, String address, LocalDateTime deliveryAt) {
        return new ShopOrderDetails("한빛건설", phone, "김현우 상주", null, address, "3호실", deliveryAt,
            "한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", placeName, null, null, null, "배송 전 연락");
    }

    private static ShopOrderDetails details() {
        return details("02-555-1234", "서울성모병원 장례식장", null, NOW.plusHours(4));
    }

    private static ShopOrderIntake intake(OrderChannel channel, long adjustment) {
        return new ShopOrderIntake(channel, 10L, "김직원", null, "카드", "꽃집에 전할 말", "월말 청구",
            PaymentTerms.MONTHLY, adjustment, adjustment == 0 ? null : "단골 할인", "key-1");
    }

    private static ShopOrder receive(ShopOrderDetails d, List<ShopOrderItem> items, ShopOrderIntake intake) {
        return ShopOrder.receive(1L, 7L, "S-20261209-AAA111", d, items, intake, NOW);
    }

    private static List<ShopOrderItem> oneItem() {
        return List.of(ShopOrderItem.direct("근조 바구니", "대", 1, 70000));
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    // ── 허용 ──

    @Test
    void 판매_설정_상품과_직접_입력_상품을_함께_접수하고_조정금액을_합계에_반영한다() {
        ShopOrder o = receive(details(),
            List.of(ShopOrderItem.of(setting(3, 4, 100000L), 2, 90000L), ShopOrderItem.direct("근조 바구니", " 대 ", 1, 70000)),
            intake(OrderChannel.PHONE, -10000));

        assertThat(o.getTotalAmount()).isEqualTo(90000L * 2 + 70000 - 10000);
        assertThat(o.getItems().get(0).getUnitPrice()).isEqualTo(90000L);
        assertThat(o.getItems().get(0).getOnurimPrice()).isEqualTo(50000L);
        assertThat(o.getItems().get(0).isDirect()).isFalse();
        ShopOrderItem direct = o.getItems().get(1);
        assertThat(direct.isDirect()).isTrue();
        assertThat(direct.getSpec()).isEqualTo("대");
        assertThat(direct.getOnurimPrice()).isNull();
        assertThat(direct.getVendorCompanyId()).isNull();
    }

    @Test
    void 판매단가를_비우면_지금_판매가로_숨긴_상품도_접수한다() {
        ShopOrder o = receive(details(), List.of(ShopOrderItem.of(setting(3, 4, 100000L), 1, null)), intake(OrderChannel.SMS, 0));
        assertThat(o.getTotalAmount()).isEqualTo(100000L);
    }

    @Test
    void 유선번호와_장소명만으로_행사_지역_없이_저장된다() {
        ShopOrder o = receive(details(), oneItem(), intake(OrderChannel.PHONE, 0));

        assertThat(o.getDetails().ordererPhone()).isEqualTo("025551234");
        assertThat(o.getDetails().deliveryAddress()).isNull();
        assertThat(o.getDetails().eventKind()).isNull();
        assertThat(o.getDetails().sido()).isNull();
    }

    @Test
    void 지역을_적으면_약칭으로_맞춘다() {
        ShopOrderDetails d = new ShopOrderDetails("홍", "01012345678", "김", null, "주소", null, NOW.plusDays(1),
            null, null, null, "서울특별시", "서초구", "FUNERAL", null);
        assertThat(receive(d, oneItem(), intake(OrderChannel.KAKAO, 0)).getDetails().sido()).isEqualTo("서울");
    }

    @Test
    void 오늘_지난_시각은_허용한다() {
        ShopOrder o = receive(details("01012345678", "장소", null, NOW.minusHours(3)), oneItem(), intake(OrderChannel.PHONE, 0));
        assertThat(o.getDetails().deliveryAt()).isEqualTo(NOW.minusHours(3));
    }

    @Test
    void 수주사가_다른_판매_상품도_함께_저장된다() {
        ShopOrder o = receive(details(), List.of(ShopOrderItem.of(setting(3, 4, 1000L), 1, null),
            ShopOrderItem.of(setting(5, 11, 1000L), 1, null)), intake(OrderChannel.PHONE, 0));
        assertThat(o.getItems()).hasSize(2);
    }

    @Test
    void 직원_접수_주문은_미발주_접수_확인됨으로_시작하고_결제_기한이_없다() {
        ShopOrder o = receive(details(), oneItem(), intake(OrderChannel.PHONE, 0));

        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
        assertThat(o.isUnchecked()).isFalse();
        assertThat(o.getCheckedAt()).isEqualTo(NOW);
        assertThat(o.getCheckedByName()).isEqualTo("김직원");
        assertThat(o.getExpiresAt()).isNull();
        assertThat(o.isExpired(NOW.plusYears(1))).isFalse();
        assertThat(o.getIntake().channel()).isEqualTo(OrderChannel.PHONE);
        assertThat(o.getIntake().internalMemo()).isEqualTo("월말 청구");
        assertThat(o.getIntake().idempotencyKey()).isEqualTo("key-1");
    }

    @Test
    void 미발주_주문은_자동_발주_결제_만료_진행_반영_대상이_아니다() {
        ShopOrder o = receive(details(), oneItem(), intake(OrderChannel.PHONE, 0));

        assertThat(o.isAwaitingOnurim()).isFalse();
        assertThat(o.markPaid(NOW)).isFalse();
        assertThat(o.expire(NOW.plusYears(1))).isFalse();
        assertThat(o.applyProgress(new OnurimProgress(OnurimProgress.DELIVERED, null, null, NOW))).isFalse();
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
    }

    // ── 거부 ──

    @Test
    void 주문자_연락처_받는_분이_없거나_틀리면_거절한다() {
        for (ShopOrderDetails d : List.of(
            new ShopOrderDetails(" ", "0255512345", "김", null, "주소", null, NOW.plusDays(1), null, null, null, null, null, null, null),
            new ShopOrderDetails("홍", "123", "김", null, "주소", null, NOW.plusDays(1), null, null, null, null, null, null, null),
            new ShopOrderDetails("홍", "0255512345", " ", null, "주소", null, NOW.plusDays(1), null, null, null, null, null, null, null),
            new ShopOrderDetails("홍", "0255512345", "김", "12", "주소", null, NOW.plusDays(1), null, null, null, null, null, null, null),
            new ShopOrderDetails("홍", "0255512345", "김", null, "주소", null, NOW.plusDays(1), null, null, null, null, null, "BIRTHDAY", null))) {
            assertCode(() -> receive(d, oneItem(), intake(OrderChannel.PHONE, 0)), ShopErrorCode.ORDER_INTAKE_INVALID);
        }
    }

    @Test
    void 장소명과_주소가_둘_다_없으면_거절한다() {
        assertCode(() -> receive(details("0255512345", " ", null, NOW.plusDays(1)), oneItem(), intake(OrderChannel.PHONE, 0)),
            ShopErrorCode.ORDER_INTAKE_INVALID);
    }

    @Test
    void 어제_배송이나_배송일시_없음은_거절한다() {
        assertCode(() -> receive(details("0255512345", "장소", null, NOW.toLocalDate().atStartOfDay().minusMinutes(1)),
            oneItem(), intake(OrderChannel.PHONE, 0)), ShopErrorCode.ORDER_INTAKE_DELIVERY_AT_INVALID);
        assertCode(() -> receive(details("0255512345", "장소", null, null), oneItem(), intake(OrderChannel.PHONE, 0)),
            ShopErrorCode.ORDER_INTAKE_DELIVERY_AT_INVALID);
    }

    @Test
    void 상품이_없거나_값이_틀리면_거절한다() {
        assertCode(() -> receive(details(), List.of(), intake(OrderChannel.PHONE, 0)), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> ShopOrderItem.direct(" ", null, 1, 1000), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> ShopOrderItem.direct("꽃", null, 0, 1000), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> ShopOrderItem.direct("꽃", null, 1, -1), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> ShopOrderItem.of(setting(3, 4, null), 1, null), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
        assertCode(() -> receive(details(), List.of(ShopOrderItem.of(setting(3, 4, 1000L), 1, null),
            ShopOrderItem.of(setting(3, 4, 1000L), 1, 2000L)), intake(OrderChannel.PHONE, 0)), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
    }

    @Test
    void 조정_후_합계가_음수면_거절한다() {
        assertCode(() -> receive(details(), oneItem(), intake(OrderChannel.PHONE, -70001)), ShopErrorCode.ORDER_INTAKE_ITEM_INVALID);
    }

    @Test
    void 접수_경로가_없거나_AI_flower_면_거절한다() {
        assertCode(() -> receive(details(), oneItem(), intake(null, 0)), ShopErrorCode.ORDER_INTAKE_INVALID);
        assertCode(() -> receive(details(), oneItem(), intake(OrderChannel.AI_FLOWER, 0)), ShopErrorCode.ORDER_INTAKE_INVALID);
    }

    @Test
    void 결제조건_6종은_접수되고_이전_값_즉시결제_기타는_거절한다() {
        for (PaymentTerms terms : PaymentTerms.values()) {
            ShopOrderIntake in = new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, null, null, null, terms, 0,
                null, "key-" + terms);
            if (terms.selectable()) {
                assertThat(receive(details(), oneItem(), in).getIntake().paymentTerms()).isEqualTo(terms);
            } else {
                assertCode(() -> receive(details(), oneItem(), in), ShopErrorCode.ORDER_INTAKE_INVALID);
            }
        }
        assertThat(java.util.Arrays.stream(PaymentTerms.values()).filter(PaymentTerms::selectable).toList())
            .containsExactly(PaymentTerms.TRANSFER, PaymentTerms.TAX_INVOICE, PaymentTerms.MONTHLY,
                PaymentTerms.SIMPLE_RECEIPT, PaymentTerms.CASH_RECEIPT, PaymentTerms.CARD);
    }

    // ── AI flower 주문의 고객 주문 상태 (자동 전이·회귀) ──

    private static ShopOrder aiFlowerOrder() {
        ShopOrderDetails d = new ShopOrderDetails("홍길동", "01012345678", "김철수", null, "서울시 강남구", null,
            NOW.plusDays(1), null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null);
        return ShopOrder.place(1L, 7L, "S-20261209-BBB222", d, List.of(ShopOrderItem.of(setting(3, 4, 60000L), 1)), NOW, 30);
    }

    @Test
    void AI_flower_주문은_접수_상태이고_결제_전에는_미확인으로_보지_않는다() {
        ShopOrder o = aiFlowerOrder();
        assertThat(o.getIntake().channel()).isEqualTo(OrderChannel.AI_FLOWER);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
        assertThat(o.isUnchecked()).isFalse();

        o.markPaid(NOW.plusMinutes(1));
        assertThat(o.isUnchecked()).isTrue();
    }

    @Test
    void 결제_기한이_지나_만료되면_고객_주문은_취소된다() {
        ShopOrder o = aiFlowerOrder();
        assertThat(o.expire(NOW.plusMinutes(30))).isTrue();
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.CANCELLED);
        assertThat(o.isUnchecked()).isFalse();
    }

    @Test
    void 온우림_배송완료면_고객_주문이_완료되고_다른_진행은_그대로다() {
        ShopOrder o = aiFlowerOrder();
        o.markPaid(NOW);
        o.markOrdered(500L, "DF-500");

        o.applyProgress(new OnurimProgress(OnurimProgress.ACCEPTED, NOW, null, NOW));
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
        o.applyProgress(new OnurimProgress(OnurimProgress.DELIVERED, NOW, NOW, NOW));
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.COMPLETED);
    }

    @Test
    void 보류_취소된_주문은_배송완료가_와도_바꾸지_않는다() {
        for (ShopCustomerOrderStatus kept : List.of(ShopCustomerOrderStatus.ON_HOLD, ShopCustomerOrderStatus.CANCELLED)) {
            ShopOrder o = aiFlowerOrder();
            o.markPaid(NOW);
            o.markOrdered(500L, "DF-500");
            o.withIntake(o.getIntake(), kept, NOW, "김직원");
            o.applyProgress(new OnurimProgress(OnurimProgress.DELIVERED, NOW, NOW, NOW));
            assertThat(o.getOrderStatus()).isEqualTo(kept);
        }
    }

    @Test
    void 결제가_끝나지_않은_주문은_만료_외에는_상태가_바뀌지_않는다() {
        ShopOrder o = aiFlowerOrder();
        assertThat(o.expire(NOW.plusMinutes(10))).isFalse();
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
    }
}

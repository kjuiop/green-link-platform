package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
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

/** 출력 화면에서 원본 주문에 반영하는 리본·카드 문구(#1125, T-027) — 허용·거부·정상 회귀 */
class ShopOrderPrintTextsTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 15, 0);

    private static ShopOrderDetails details() {
        return new ShopOrderDetails("한빛건설", "02-555-1234", "김현우 상주", null, null, "3호실", NOW.plusDays(1),
            "한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", "서울성모병원 장례식장", null, null, "FUNERAL", "배송 전 연락");
    }

    private static List<ShopOrderItem> items() {
        return List.of(ShopOrderItem.direct("근조 바구니", "대", 1, 70000));
    }

    private static ShopOrder received() {
        return ShopOrder.receive(1L, 7L, "S-20261211-AAA111", details(), items(),
            new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, "카드", "꽃집 메모", "내부 메모",
                PaymentTerms.MONTHLY, 0, null, "key-1"), NOW);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 접수_주문은_리본_카드_문구만_바꾸고_나머지는_그대로다() {
        ShopOrder o = received();

        List<String> changes = o.changePrintTexts("한빛건설 일동", "  근조  ", "카드");

        assertThat(changes).containsExactly("리본 왼쪽", "리본 오른쪽");
        assertThat(o.getDetails().ribbonLeft()).isEqualTo("한빛건설 일동");
        assertThat(o.getDetails().ribbonRight()).isEqualTo("근조");
        assertThat(o.getDetails().receiverName()).isEqualTo("김현우 상주");
        assertThat(o.getIntake().internalMemo()).isEqualTo("내부 메모");
        assertThat(o.getIntake().idempotencyKey()).isEqualTo("key-1");
        assertThat(o.getTotalAmount()).isEqualTo(70000);
        assertThat(o.isItemsReplaced()).isFalse();
    }

    @Test
    void 같은_문구면_바뀐_항목이_없다_빈_카드는_지운다() {
        ShopOrder o = received();
        assertThat(o.changePrintTexts("한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", "카드")).isEmpty();
        assertThat(o.changePrintTexts("한빛건설 임직원 일동", "삼가 고인의 명복을 빕니다", " ")).containsExactly("카드 문구");
        assertThat(o.getIntake().cardMessage()).isNull();
    }

    @Test
    void 보류_주문도_바꿀_수_있다() {
        ShopOrder o = received();
        o.changeStatus(ShopOrderStatusChange.HOLD);
        assertThat(o.changePrintTexts("a", "b", null)).isNotEmpty();
    }

    @Test
    void 완료_취소_발주된_주문은_거부한다() {
        ShopOrder completed = received();
        completed.changeStatus(ShopOrderStatusChange.COMPLETE);
        assertCode(() -> completed.changePrintTexts("a", "b", null), ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);

        ShopOrder cancelled = received();
        cancelled.changeStatus(ShopOrderStatusChange.CANCEL);
        assertCode(() -> cancelled.changePrintTexts("a", "b", null), ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);

        ShopOrder ordered = ShopOrder.restore(5L, 0L, "S-1", 1L, 7L, ShopOrderStatus.ORDERED, details(), 70000L, null,
            NOW, items());
        assertCode(() -> ordered.changePrintTexts("a", "b", null), ShopErrorCode.ORDER_REVISE_NOT_ALLOWED);
    }

    @Test
    void 길이를_넘으면_거부한다() {
        ShopOrder o = received();
        assertCode(() -> o.changePrintTexts("가".repeat(101), null, null), ShopErrorCode.PRINT_INVALID);
        assertCode(() -> o.changePrintTexts(null, null, "가".repeat(501)), ShopErrorCode.PRINT_INVALID);
    }
}

package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange.CANCEL;
import static com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange.COMPLETE;
import static com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange.HOLD;
import static com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange.RESUME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 고객 주문 상태 변경 규칙(#1091) */
class ShopOrderStatusChangeTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 9, 0);

    private static ShopOrder order(ShopOrderStatus status, ShopCustomerOrderStatus orderStatus) {
        ShopOrderDetails d = new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "서울 종로구 1", null,
            NOW.plusDays(1), null, null, "서울대병원 장례식장", "서울", "종로구", "FUNERAL", null);
        return ShopOrder.restore(5L, 0L, "S-20261210-AAA111", 1L, 7L, status, d, 70000L, null, NOW.minusHours(1),
                List.of(ShopOrderItem.direct("근조 3단", null, 1, 70000L)))
            .withIntake(null, orderStatus, null, null);
    }

    private static void rejects(ShopOrder o, ShopOrderStatusChange change, ShopErrorCode code) {
        ShopCustomerOrderStatus before = o.getOrderStatus();
        assertThatThrownBy(() -> o.changeStatus(change)).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
        assertThat(o.getOrderStatus()).isEqualTo(before);
    }

    @Test
    void 접수는_보류하고_보류는_접수로_되돌린다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        o.changeStatus(HOLD);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.ON_HOLD);
        o.changeStatus(RESUME);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
    }

    @Test
    void 발주된_주문도_보류할_수_있다() {
        ShopOrder o = order(ShopOrderStatus.ORDERED, ShopCustomerOrderStatus.RECEIVED);
        o.changeStatus(HOLD);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.ON_HOLD);
    }

    @Test
    void 같은_상태로는_바꿀_수_없다() {
        rejects(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.ON_HOLD), HOLD,
            ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
        rejects(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED), RESUME,
            ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
    }

    @Test
    void 미발주와_발주완료_주문은_완료한다() {
        for (ShopOrderStatus s : new ShopOrderStatus[]{ShopOrderStatus.NOT_DISPATCHED, ShopOrderStatus.ORDERED}) {
            ShopOrder o = order(s, ShopCustomerOrderStatus.RECEIVED);
            o.changeStatus(COMPLETE);
            assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.COMPLETED);
        }
    }

    @Test
    void 발주_대기나_실패_주문과_보류_주문은_완료할_수_없다() {
        rejects(order(ShopOrderStatus.PAID, ShopCustomerOrderStatus.RECEIVED), COMPLETE,
            ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
        rejects(order(ShopOrderStatus.ORDER_FAILED, ShopCustomerOrderStatus.RECEIVED), COMPLETE,
            ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
        rejects(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.ON_HOLD), COMPLETE,
            ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
    }

    @Test
    void 미발주_주문은_접수와_보류에서_취소한다() {
        for (ShopCustomerOrderStatus from : new ShopCustomerOrderStatus[]{
            ShopCustomerOrderStatus.RECEIVED, ShopCustomerOrderStatus.ON_HOLD}) {
            ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, from);
            o.changeStatus(CANCEL);
            assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.CANCELLED);
            assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
        }
    }

    @Test
    void 결제된_주문과_발주된_주문은_취소할_수_없다() {
        rejects(order(ShopOrderStatus.PAID, ShopCustomerOrderStatus.RECEIVED), CANCEL, ShopErrorCode.ORDER_CANCEL_PAID);
        rejects(order(ShopOrderStatus.ORDER_FAILED, ShopCustomerOrderStatus.ON_HOLD), CANCEL,
            ShopErrorCode.ORDER_CANCEL_PAID);
        rejects(order(ShopOrderStatus.ORDERED, ShopCustomerOrderStatus.RECEIVED), CANCEL,
            ShopErrorCode.ORDER_CANCEL_DISPATCHED);
    }

    @Test
    void 완료나_취소된_주문은_더_바꾸지_않는다() {
        for (ShopCustomerOrderStatus done : new ShopCustomerOrderStatus[]{
            ShopCustomerOrderStatus.COMPLETED, ShopCustomerOrderStatus.CANCELLED}) {
            for (ShopOrderStatusChange c : ShopOrderStatusChange.values()) {
                rejects(order(ShopOrderStatus.NOT_DISPATCHED, done), c, ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
            }
        }
    }

    @Test
    void 결제_전이나_만료된_주문은_바꾸지_않는다() {
        for (ShopOrderStatus s : new ShopOrderStatus[]{ShopOrderStatus.PAYMENT_PENDING, ShopOrderStatus.EXPIRED}) {
            for (ShopOrderStatusChange c : ShopOrderStatusChange.values()) {
                rejects(order(s, ShopCustomerOrderStatus.RECEIVED), c, ShopErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED);
            }
        }
    }

    @Test
    void 온우림_배송완료_자동_완료는_접수일_때만_그대로() {
        OnurimProgress delivered = new OnurimProgress(OnurimProgress.DELIVERED, null, NOW, NOW, "가게");
        ShopOrder received = order(ShopOrderStatus.ORDERED, ShopCustomerOrderStatus.RECEIVED);
        received.applyProgress(delivered);
        assertThat(received.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.COMPLETED);

        ShopOrder held = order(ShopOrderStatus.ORDERED, ShopCustomerOrderStatus.ON_HOLD);
        held.applyProgress(delivered);
        assertThat(held.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.ON_HOLD);
    }
}

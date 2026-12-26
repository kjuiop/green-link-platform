package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatusChange;
import com.greenlink.shopcore.domain.order.model.ShopCustomerOrderStatus;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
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

/** 직원 발주 확정 상태 전이(#1107) — 허용·거부·정상 회귀 */
class ShopOrderDispatchTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 9, 0);

    private static ShopOrderDetails details(String sido, String sigungu, String eventKind, String address) {
        return new ShopOrderDetails("홍길동", "01012345678", "김상주", null, address, null,
            NOW.plusDays(1), null, null, "서울대병원 장례식장", sido, sigungu, eventKind, null);
    }

    private static ShopOrder order(ShopOrderStatus status, ShopCustomerOrderStatus orderStatus, ShopOrderDetails d) {
        return ShopOrder.restore(5L, 0L, "S-20261211-AAA111", 1L, 7L, status, d, 90000L, null, NOW.minusHours(1),
                List.of(ShopOrderItem.restore(31L, null, null, null, null, "근조 3단", "대", 1, 90000L, null, 90000L, 12L)))
            .withIntake(null, orderStatus, NOW, "직원");
    }

    private static ShopOrder order(ShopOrderStatus status, ShopCustomerOrderStatus orderStatus) {
        return order(status, orderStatus, details("서울", "종로구", "FUNERAL", "서울 종로구 1"));
    }

    private static BrandSaleSetting product() {
        return BrandSaleSetting.of(41L, 1L, 101L, 3L, 70000L, true, "가게", "근조화환 3단", null, 0, null,
            53000, true, false, true, true, NOW);
    }

    private static List<ShopOrderItem> mapped(ShopOrder o) {
        return o.getItems().stream().map(i -> i.dispatchAs(product())).toList();
    }

    @Test
    void 미발주_접수_주문만_발주할_수_있다() {
        assertThat(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED).isDispatchable()).isTrue();
        assertThat(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.ON_HOLD).isDispatchable()).isFalse();
        assertThat(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.COMPLETED).isDispatchable()).isFalse();
        assertThat(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.CANCELLED).isDispatchable()).isFalse();
        for (ShopOrderStatus s : new ShopOrderStatus[]{ShopOrderStatus.ORDERED, ShopOrderStatus.PAID,
            ShopOrderStatus.ORDER_FAILED, ShopOrderStatus.PAYMENT_PENDING, ShopOrderStatus.EXPIRED}) {
            assertThat(order(s, ShopCustomerOrderStatus.RECEIVED).isDispatchable()).as(s.name()).isFalse();
        }
    }

    @Test
    void 발주_확정하면_발주완료_줄_매핑_진행_발주대기() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);

        assertThat(o.markDispatched(mapped(o), "S-20261211-AAA111", 500L, "DF-500", "가게", NOW)).isTrue();

        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
        assertThat(o.isItemsReplaced()).isTrue();
        assertThat(o.isRevised()).isFalse();
        assertThat(o.getHandOff().onurimOrderId()).isEqualTo(500L);
        assertThat(o.getHandOff().onurimOrderNumber()).isEqualTo("DF-500");
        assertThat(o.getProgress().status()).isEqualTo(OnurimProgress.PENDING);
        assertThat(o.getProgress().vendorName()).isEqualTo("가게");
        ShopOrderItem item = o.getItems().getFirst();
        // 고객 쪽 스냅샷은 그대로, 온우림 상품·수주사·발주가만
        assertThat(item.getName()).isEqualTo("근조 3단");
        assertThat(item.getSpec()).isEqualTo("대");
        assertThat(item.getUnitPrice()).isEqualTo(90000L);
        assertThat(item.getOwnProductId()).isEqualTo(12L);
        assertThat(item.getSaleSettingId()).isNull();
        assertThat(item.getOnurimProductId()).isEqualTo(101L);
        assertThat(item.getVendorCompanyId()).isEqualTo(3L);
        assertThat(item.getOnurimPrice()).isEqualTo(53000L);
        assertThat(o.getTotalAmount()).isEqualTo(90000L);
        // 발주 후에는 수정·취소 대상이 아니다(기존 규칙 회귀)
        assertThat(o.isRevisable()).isFalse();
        assertThat(o.isDispatchable()).isFalse();
    }

    @Test
    void 이미_발주된_주문은_다시_기록하지_않는다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        o.markDispatched(mapped(o), "S-20261211-AAA111", 500L, "DF-500", "가게", NOW);

        assertThat(o.markDispatched(mapped(o), "S-20261211-AAA111", 600L, "DF-600", "다른가게", NOW)).isFalse();
        assertThat(o.getHandOff().onurimOrderNumber()).isEqualTo("DF-500");
    }

    @Test
    void 그사이_보류된_주문도_온우림_주문이_생겼으면_기록한다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.ON_HOLD);
        assertThat(o.markDispatched(mapped(o), "S-20261211-AAA111", 500L, "DF-500", "가게", NOW)).isTrue();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.ON_HOLD);
    }

    @Test
    void 줄_수가_다르거나_온우림_상품이_없는_매핑은_거부한다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        assertThatThrownBy(() -> o.markDispatched(List.of(), "S-20261211-AAA111", 500L, "DF-500", "가게", NOW))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_DISPATCH_INVALID));
        assertThatThrownBy(() -> o.markDispatched(o.getItems(), "S-20261211-AAA111", 500L, "DF-500", "가게", NOW))
            .isInstanceOf(ShopBusinessException.class);
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
    }

    @Test
    void 발주_필수값이_빠지면_항목_이름을_돌려준다() {
        ShopOrder full = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        assertThat(full.missingForDispatch()).isEmpty();

        ShopOrder empty = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED,
            details(null, null, null, null));
        // 장소명만 있어도 배송지는 채워진 것(#1192)
        assertThat(empty.missingForDispatch()).containsExactly("시도", "시군구", "행사 종류");
    }

    @Test
    void 배송지는_장소명이나_주소_중_하나만_있으면_된다() {
        ShopOrderDetails placeOnly = new ShopOrderDetails("홍길동", "01012345678", "김상주", null, null, null,
            NOW.plusDays(1), null, null, "서울 강남구 성모병원", "서울", "강남구", "FUNERAL", null);
        ShopOrderDetails addressOnly = new ShopOrderDetails("홍길동", "01012345678", "김상주", null, "서울 강남구 성모병원",
            null, NOW.plusDays(1), null, null, null, "서울", "강남구", "FUNERAL", null);
        ShopOrderDetails none = new ShopOrderDetails("홍길동", "01012345678", "김상주", null, " ", null,
            NOW.plusDays(1), null, null, null, "서울", "강남구", "FUNERAL", null);

        assertThat(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED, placeOnly).missingForDispatch()).isEmpty();
        assertThat(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED, addressOnly).missingForDispatch()).isEmpty();
        assertThat(order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED, none).missingForDispatch())
            .containsExactly("배송지");
    }

    @Test
    void 세종은_시군구가_없어도_된다() {
        ShopOrder sejong = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED,
            details("세종", null, "OTHER", "세종 한누리대로 1"));
        assertThat(sejong.missingForDispatch()).isEmpty();
    }

    // ---- #1109 온우림 취소 후 다시 발주 · 고객 주문 취소 ----

    private static ShopOrder dispatchedStaff(String onurimStatus) {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED)
            .withIntake(new ShopOrderIntake(OrderChannel.PHONE, 10L, "직원", null, null, null, null, null, 0, null, null),
                ShopCustomerOrderStatus.RECEIVED, NOW, "직원");
        o.markDispatched(mapped(o), o.nextOnurimRef(), 500L, "DF-500", "가게", NOW);
        if (onurimStatus != null) {
            o.applyProgress(new OnurimProgress(onurimStatus, null, null, NOW, "가게"));
        }
        return o;
    }

    @Test
    void 처음_발주는_주문번호를_참조번호로_쓴다() {
        ShopOrder o = dispatchedStaff(null);
        assertThat(o.getOnurimRef()).isEqualTo("S-20261211-AAA111");
    }

    @Test
    void 온우림에서_취소된_직원_주문은_새_참조번호로_다시_발주한다() {
        ShopOrder o = dispatchedStaff(OnurimProgress.CANCELLED);
        assertThat(o.isOnurimCancelled()).isTrue();
        assertThat(o.isDispatchable()).isTrue();
        assertThat(o.nextOnurimRef()).isEqualTo("S-20261211-AAA111-2");

        assertThat(o.markDispatched(mapped(o), o.nextOnurimRef(), 600L, "DF-600", "새가게", NOW)).isTrue();
        assertThat(o.getOnurimRef()).isEqualTo("S-20261211-AAA111-2");
        assertThat(o.getHandOff().onurimOrderNumber()).isEqualTo("DF-600");
        assertThat(o.getProgress().status()).isEqualTo(OnurimProgress.PENDING);
        assertThat(o.isDispatchable()).isFalse();

        // 또 취소되면 -3
        o.applyProgress(new OnurimProgress(OnurimProgress.CANCELLED, null, null, NOW, "새가게"));
        assertThat(o.nextOnurimRef()).isEqualTo("S-20261211-AAA111-3");
    }

    @Test
    void 진행_중이거나_끝난_발주는_다시_발주할_수_없다() {
        for (String st : new String[]{null, OnurimProgress.PENDING, OnurimProgress.ACCEPTED, OnurimProgress.DELIVERED,
            OnurimProgress.REJECTED}) {
            ShopOrder o = dispatchedStaff(st);
            assertThat(o.isDispatchable()).as(String.valueOf(st)).isFalse();
            assertThat(o.markDispatched(mapped(o), "S-20261211-AAA111-2", 600L, "DF-600", "새가게", NOW))
                .as(String.valueOf(st)).isFalse();
        }
    }

    @Test
    void 온우림_취소여도_보류_주문이나_AI_flower_주문은_다시_발주하지_않는다() {
        ShopOrder held = dispatchedStaff(OnurimProgress.CANCELLED);
        held.changeStatus(ShopOrderStatusChange.HOLD);
        assertThat(held.isDispatchable()).isFalse();

        ShopOrder ai = order(ShopOrderStatus.ORDERED, ShopCustomerOrderStatus.RECEIVED);
        ai.applyProgress(new OnurimProgress(OnurimProgress.CANCELLED, null, null, NOW, "가게"));
        assertThat(ai.isOnurimCancelled()).isFalse();
        assertThat(ai.isDispatchable()).isFalse();
    }

    @Test
    void 온우림에서_취소된_직원_주문은_고객_주문도_취소할_수_있고_확인_필요에서_빠진다() {
        ShopOrder o = dispatchedStaff(OnurimProgress.CANCELLED);
        assertThat(com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter.ATTENTION.matches(o, NOW)).isTrue();

        o.changeStatus(ShopOrderStatusChange.CANCEL);

        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.CANCELLED);
        assertThat(com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter.ATTENTION.matches(o, NOW)).isFalse();
        // 거절·취소 필터는 그대로(직접 찾아볼 때)
        assertThat(com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter.REJECTED_OR_CANCELLED.matches(o, NOW)).isTrue();
    }

    @Test
    void 온우림_발주가_살아_있으면_고객_주문을_취소할_수_없다() {
        // 배송 완료는 고객 주문이 이미 완료라 취소 대상이 아니다
        ShopOrder delivered = dispatchedStaff(OnurimProgress.DELIVERED);
        assertThatThrownBy(() -> delivered.changeStatus(ShopOrderStatusChange.CANCEL)).isInstanceOf(ShopBusinessException.class);
        for (String st : new String[]{null, OnurimProgress.PENDING, OnurimProgress.ACCEPTED, OnurimProgress.REJECTED}) {
            ShopOrder o = dispatchedStaff(st);
            assertThatThrownBy(() -> o.changeStatus(ShopOrderStatusChange.CANCEL))
                .as(String.valueOf(st))
                .isInstanceOfSatisfying(ShopBusinessException.class,
                    e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_CANCEL_DISPATCHED));
            assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.RECEIVED);
        }
        // AI flower 발주 주문은 온우림 취소여도 그대로(결제 환불이 필요)
        ShopOrder ai = order(ShopOrderStatus.ORDERED, ShopCustomerOrderStatus.RECEIVED);
        ai.applyProgress(new OnurimProgress(OnurimProgress.CANCELLED, null, null, NOW, "가게"));
        assertThatThrownBy(() -> ai.changeStatus(ShopOrderStatusChange.CANCEL)).isInstanceOf(ShopBusinessException.class);
    }

    @Test
    void 온우림_참조번호는_최근_발주부터_주문번호까지() {
        ShopOrder notYet = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        assertThat(notYet.onurimRefs()).isEmpty();

        ShopOrder once = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        once.markDispatched(mapped(once), "S-20261211-AAA111", 500L, "DF-500", "가게", NOW);
        assertThat(once.onurimRefs()).containsExactly("S-20261211-AAA111");

        ShopOrder third = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        third.markDispatched(mapped(third), "S-20261211-AAA111-3", 502L, "DF-502", "가게", NOW);
        assertThat(third.onurimRefs()).containsExactly("S-20261211-AAA111-3", "S-20261211-AAA111-2", "S-20261211-AAA111");
    }
}

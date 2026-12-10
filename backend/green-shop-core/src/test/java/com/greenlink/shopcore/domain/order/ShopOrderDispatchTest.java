package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.OnurimProgress;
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

        assertThat(o.markDispatched(mapped(o), 500L, "DF-500", "가게", NOW)).isTrue();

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
        o.markDispatched(mapped(o), 500L, "DF-500", "가게", NOW);

        assertThat(o.markDispatched(mapped(o), 600L, "DF-600", "다른가게", NOW)).isFalse();
        assertThat(o.getHandOff().onurimOrderNumber()).isEqualTo("DF-500");
    }

    @Test
    void 그사이_보류된_주문도_온우림_주문이_생겼으면_기록한다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.ON_HOLD);
        assertThat(o.markDispatched(mapped(o), 500L, "DF-500", "가게", NOW)).isTrue();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        assertThat(o.getOrderStatus()).isEqualTo(ShopCustomerOrderStatus.ON_HOLD);
    }

    @Test
    void 줄_수가_다르거나_온우림_상품이_없는_매핑은_거부한다() {
        ShopOrder o = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        assertThatThrownBy(() -> o.markDispatched(List.of(), 500L, "DF-500", "가게", NOW))
            .isInstanceOfSatisfying(ShopBusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.ORDER_DISPATCH_INVALID));
        assertThatThrownBy(() -> o.markDispatched(o.getItems(), 500L, "DF-500", "가게", NOW))
            .isInstanceOf(ShopBusinessException.class);
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.NOT_DISPATCHED);
    }

    @Test
    void 발주_필수값이_빠지면_항목_이름을_돌려준다() {
        ShopOrder full = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED);
        assertThat(full.missingForDispatch()).isEmpty();

        ShopOrder empty = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED,
            details(null, null, null, null));
        assertThat(empty.missingForDispatch()).containsExactly("시도", "시군구", "행사 종류", "배송 주소");
    }

    @Test
    void 세종은_시군구가_없어도_된다() {
        ShopOrder sejong = order(ShopOrderStatus.NOT_DISPATCHED, ShopCustomerOrderStatus.RECEIVED,
            details("세종", null, "OTHER", "세종 한누리대로 1"));
        assertThat(sejong.missingForDispatch()).isEmpty();
    }
}

package com.greenlink.shopcore.domain.order;

import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.order.model.CustomerProgress;
import com.greenlink.shopcore.domain.order.model.OnurimProgress;
import com.greenlink.shopcore.domain.order.model.ShopOrderProgressFilter;
import com.greenlink.shopcore.domain.order.model.ShopOrderStatus;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopOrderTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 10, 0);

    private static BrandSaleSetting setting(long id, long vendor, Long salePrice) {
        return BrandSaleSetting.of(id, 1L, 100 + id, vendor, salePrice, true, "가게" + vendor, "상품" + id,
            null, 0, null, 50000, true, false, true, true, NOW);
    }

    private static ShopOrderDetails details(String ordererPhone, LocalDateTime deliveryAt) {
        return new ShopOrderDetails("홍길동", ordererPhone, "김철수", "010-9999-8888", "서울시 강남구", " 3층 ",
            deliveryAt, "축 발전", null, "가상장례식장", "서울", "강남구", "FUNERAL", null);
    }

    private static ShopOrder place(List<ShopOrderItem> items) {
        return ShopOrder.place(1L, 7L, "S-20261202-ABC234", details("010-1234-5678", NOW.plusDays(1)), items, NOW, 30);
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 접수하면_금액은_판매금액_x_수량의_합이고_결제대기이며_만료시각은_접수후_기한이다() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 2), ShopOrderItem.of(setting(2, 3, 30000L), 1)));

        assertThat(o.getTotalAmount()).isEqualTo(150000L);
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.PAYMENT_PENDING);
        assertThat(o.getExpiresAt()).isEqualTo(NOW.plusMinutes(30));
        assertThat(o.getBrandId()).isEqualTo(1L);
        assertThat(o.getCompanyId()).isEqualTo(7L);
    }

    @Test
    void 받는_분_휴대폰은_비워도_되고_적으면_형식을_본다() {
        List<ShopOrderItem> items = List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1));
        LocalDateTime at = NOW.plusDays(1);

        ShopOrder o = ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", " ", "주소", null,
            at, null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null), items, NOW, 30);
        assertThat(o.getDetails().receiverPhone()).isNull();

        assertCode(() -> ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", "123", "주소",
            null, at, null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null), items, NOW, 30), ShopErrorCode.ORDER_INFO_INVALID);
    }

    @Test
    void 행사_정보는_다듬어_저장하고_시도는_약칭_행사_종류는_정해진_값만() {
        List<ShopOrderItem> items = List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1));
        LocalDateTime at = NOW.plusDays(1);

        ShopOrder o = ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", null, "주소", null,
            at, null, null, " 가상장례식장 ", "서울특별시", "구로구", "FUNERAL", " 빈소 3호 "), items, NOW, 30);
        assertThat(o.getDetails().placeName()).isEqualTo("가상장례식장");
        assertThat(o.getDetails().sido()).isEqualTo("서울");
        assertThat(o.getDetails().eventKind()).isEqualTo("FUNERAL");
        assertThat(o.getDetails().memo()).isEqualTo("빈소 3호");

        assertCode(() -> ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", null, "주소", null,
            at, null, null, "장소", "서울", "구로구", "PARTY", null), items, NOW, 30), ShopErrorCode.ORDER_INFO_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", null, "주소", null,
            at, null, null, "장소", "서울", "구로구", "FUNERAL", "가".repeat(501)), items, NOW, 30), ShopErrorCode.ORDER_INFO_INVALID);
    }

    @Test
    void 온우림_발주_필수값_장소이름_지역_행사종류가_없으면_거절한다() {
        LocalDateTime at = NOW.plusDays(1);
        List<ShopOrderItem> items = List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1));
        for (String[] v : new String[][]{
            {" ", "서울", "구로구", "FUNERAL"}, {"장소", null, "구로구", "FUNERAL"},
            {"장소", "서울", "", "FUNERAL"}, {"장소", "서울", "구로구", null}}) {
            assertCode(() -> ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", null, "주소",
                null, at, null, null, v[0], v[1], v[2], v[3], null), items, NOW, 30), ShopErrorCode.ORDER_INFO_INVALID);
        }
    }

    @Test
    void 연락처는_숫자만_남기고_공백은_다듬고_빈_선택값은_null이다() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));

        assertThat(o.getDetails().ordererPhone()).isEqualTo("01012345678");
        assertThat(o.getDetails().receiverPhone()).isEqualTo("01099998888");
        assertThat(o.getDetails().deliveryAddressDetail()).isEqualTo("3층");
        assertThat(o.getDetails().ribbonRight()).isNull();
    }

    @Test
    void 품목은_접수_시점의_가격을_복사한다() {
        BrandSaleSetting s = setting(1, 3, 60000L);
        ShopOrderItem item = ShopOrderItem.of(s, 3);

        assertThat(item.getUnitPrice()).isEqualTo(60000L);
        assertThat(item.getOnurimPrice()).isEqualTo(50000L);
        assertThat(item.getLineAmount()).isEqualTo(180000L);
        assertThat(item.getVendorCompanyId()).isEqualTo(3L);
    }

    @Test
    void 수량은_1에서_99까지만_허용한다() {
        BrandSaleSetting s = setting(1, 3, 60000L);

        assertThat(ShopOrderItem.of(s, 1).getQuantity()).isEqualTo(1);
        assertThat(ShopOrderItem.of(s, 99).getQuantity()).isEqualTo(99);
        assertCode(() -> ShopOrderItem.of(s, 0), ShopErrorCode.ORDER_ITEM_INVALID);
        assertCode(() -> ShopOrderItem.of(s, 100), ShopErrorCode.ORDER_ITEM_INVALID);
    }

    @Test
    void 판매금액이_없는_상품은_품목으로_만들_수_없다() {
        assertCode(() -> ShopOrderItem.of(setting(1, 3, null), 1), ShopErrorCode.ORDER_ITEM_INVALID);
    }

    @Test
    void 품목은_1개에서_10개까지만_허용한다() {
        assertCode(() -> place(List.of()), ShopErrorCode.ORDER_ITEM_INVALID);

        List<ShopOrderItem> ten = java.util.stream.LongStream.rangeClosed(1, 10)
            .mapToObj(i -> ShopOrderItem.of(setting(i, 3, 1000L), 1)).toList();
        assertThat(place(ten).getItems()).hasSize(10);

        List<ShopOrderItem> eleven = java.util.stream.LongStream.rangeClosed(1, 11)
            .mapToObj(i -> ShopOrderItem.of(setting(i, 3, 1000L), 1)).toList();
        assertCode(() -> place(eleven), ShopErrorCode.ORDER_ITEM_INVALID);
    }

    @Test
    void 같은_상품을_두_번_담으면_거부한다() {
        assertCode(() -> place(List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1), ShopOrderItem.of(setting(1, 3, 1000L), 2))),
            ShopErrorCode.ORDER_ITEM_INVALID);
    }

    @Test
    void 한_주문에_서로_다른_수주사_상품이_섞이면_거부한다() {
        assertCode(() -> place(List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1), ShopOrderItem.of(setting(2, 4, 1000L), 1))),
            ShopErrorCode.ORDER_VENDOR_MIXED);
    }

    @Test
    void 배송_일시가_현재_이전이거나_같으면_거부한다() {
        List<ShopOrderItem> items = List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1));

        assertCode(() -> ShopOrder.place(1L, 7L, "N", details("01012345678", NOW), items, NOW, 30),
            ShopErrorCode.ORDER_DELIVERY_AT_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "N", details("01012345678", null), items, NOW, 30),
            ShopErrorCode.ORDER_DELIVERY_AT_INVALID);
        assertThat(ShopOrder.place(1L, 7L, "N", details("01012345678", NOW.plusSeconds(1)), items, NOW, 30)).isNotNull();
    }

    @Test
    void 휴대폰_번호_형식이_틀리면_거부한다() {
        List<ShopOrderItem> items = List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1));

        assertCode(() -> ShopOrder.place(1L, 7L, "N", details("02-123-4567", NOW.plusDays(1)), items, NOW, 30),
            ShopErrorCode.ORDER_INFO_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "N", details("", NOW.plusDays(1)), items, NOW, 30),
            ShopErrorCode.ORDER_INFO_INVALID);
    }

    @Test
    void 이름과_주소가_비었거나_너무_길면_거부한다() {
        List<ShopOrderItem> items = List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1));
        LocalDateTime at = NOW.plusDays(1);

        assertCode(() -> ShopOrder.place(1L, 7L, "N",
            new ShopOrderDetails(" ", "01012345678", "김", "01012345678", "주소", null, at, null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null), items, NOW, 30),
            ShopErrorCode.ORDER_INFO_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "N",
            new ShopOrderDetails("홍", "01012345678", "김", "01012345678", "가".repeat(201), null, at, null, null, "가상장례식장", "서울", "강남구", "FUNERAL", null), items, NOW, 30),
            ShopErrorCode.ORDER_INFO_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "N",
            new ShopOrderDetails("홍", "01012345678", "김", "01012345678", "주소", null, at, "가".repeat(101), null, "가상장례식장", "서울", "강남구", "FUNERAL", null), items, NOW, 30),
            ShopErrorCode.ORDER_INFO_INVALID);
    }

    @Test
    void 결제대기이고_기한이_지나면_만료로_바뀐다() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1)));

        assertThat(o.expire(NOW.plusMinutes(30))).isTrue();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.EXPIRED);
    }

    @Test
    void 기한_전에는_만료로_바뀌지_않는다() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1)));

        assertThat(o.expire(NOW.plusMinutes(30).minusSeconds(1))).isFalse();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.PAYMENT_PENDING);
    }

    @Test
    void 이미_만료된_주문은_다시_만료_처리되지_않는다() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1)));
        o.expire(NOW.plusHours(1));

        assertThat(o.expire(NOW.plusHours(2))).isFalse();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.EXPIRED);
    }

    @Test
    void 주문자_휴대폰은_형식이_달라도_숫자가_같으면_일치한다() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 1000L), 1)));

        assertThat(o.matchesOrdererPhone("010 1234 5678")).isTrue();
        assertThat(o.matchesOrdererPhone("010-1234-0000")).isFalse();
        assertThat(o.matchesOrdererPhone(null)).isFalse();
    }

    @Test
    void 결제_완료는_결제_대기이면서_기한_전일_때만() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        assertThat(o.markPaid(NOW.plusMinutes(30))).isFalse();
        assertThat(o.markPaid(NOW.plusMinutes(1))).isTrue();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.PAID);
        assertThat(o.getHandOff().nextAttemptAt()).isEqualTo(NOW.plusMinutes(1));
        assertThat(o.markPaid(NOW.plusMinutes(2))).isFalse();
        assertThat(o.expire(NOW.plusHours(1))).isFalse();
    }

    @Test
    void 연결_실패는_12번째에_발주_실패가_되고_거절은_바로_발주_실패() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        o.markPaid(NOW);
        for (int i = 1; i < 12; i++) {
            assertThat(o.markAttemptFailed("연결", true, NOW, 12, java.time.Duration.ofMinutes(5))).isTrue();
            assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.PAID);
            assertThat(o.getHandOff().attempts()).isEqualTo(i);
        }
        o.markAttemptFailed("연결", true, NOW, 12, java.time.Duration.ofMinutes(5));
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.ORDER_FAILED);
        assertThat(o.getHandOff().nextAttemptAt()).isNull();

        assertThat(o.retryOrder(NOW)).isTrue();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.PAID);
        assertThat(o.getHandOff().attempts()).isZero();
        o.markAttemptFailed("거절", false, NOW, 12, java.time.Duration.ofMinutes(5));
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.ORDER_FAILED);
        assertThat(o.getHandOff().failReason()).isEqualTo("거절");
    }

    @Test
    void 발주_완료는_결제_완료에서만_되고_이후_실패_기록은_무시된다() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        assertThat(o.markOrdered(1L, "DF-1")).isFalse();
        o.markPaid(NOW);
        assertThat(o.markOrdered(500L, "DF-500")).isTrue();
        assertThat(o.getStatus()).isEqualTo(ShopOrderStatus.ORDERED);
        assertThat(o.markAttemptFailed("늦은 실패", true, NOW, 12, java.time.Duration.ofMinutes(5))).isFalse();
        assertThat(o.getHandOff().onurimOrderNumber()).isEqualTo("DF-500");
    }

    private static ShopOrder ordered() {
        ShopOrder o = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        o.markPaid(NOW);
        o.markOrdered(500L, "DF-500");
        return o;
    }

    @Test
    void 고객_진행_단계는_온우림_상태를_단순하게_보여주고_거절_취소_발주실패는_확인중() {
        ShopOrder pending = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        assertThat(pending.customerProgress()).isEqualTo(CustomerProgress.PAYMENT_PENDING);

        ShopOrder o = ordered();
        assertThat(o.customerProgress()).isEqualTo(CustomerProgress.WAITING);
        String[][] cases = {{"PENDING", "WAITING"}, {"ACCEPTED", "PREPARING"}, {"DELIVERED", "DELIVERED"},
            {"REJECTED", "CHECKING"}, {"CANCELLED", "CHECKING"}};
        for (String[] c : cases) {
            o.applyProgress(new OnurimProgress(c[0], null, null, NOW));
            assertThat(o.customerProgress()).isEqualTo(CustomerProgress.valueOf(c[1]));
        }

        ShopOrder failed = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        failed.markPaid(NOW);
        failed.markAttemptFailed("거절", false, NOW, 12, java.time.Duration.ofMinutes(5));
        assertThat(failed.customerProgress()).isEqualTo(CustomerProgress.CHECKING);
    }

    @Test
    void 진행_상태는_발주_완료에만_반영되고_끝난_상태는_다시_묻지_않는다() {
        ShopOrder pending = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        assertThat(pending.applyProgress(new OnurimProgress("ACCEPTED", NOW, null, NOW))).isFalse();
        assertThat(pending.needsProgressRefresh(NOW, java.time.Duration.ofMinutes(1))).isFalse();

        ShopOrder o = ordered();
        assertThat(o.needsProgressRefresh(NOW, java.time.Duration.ofMinutes(1))).isTrue();
        o.applyProgress(new OnurimProgress("ACCEPTED", NOW, null, NOW));
        assertThat(o.needsProgressRefresh(NOW.plusSeconds(59), java.time.Duration.ofMinutes(1))).isFalse();
        assertThat(o.needsProgressRefresh(NOW.plusMinutes(1), java.time.Duration.ofMinutes(1))).isTrue();
        o.applyProgress(new OnurimProgress("DELIVERED", NOW, NOW.plusHours(1), NOW.plusHours(1)));
        assertThat(o.needsProgressRefresh(NOW.plusDays(1), java.time.Duration.ofMinutes(1))).isFalse();
    }

    @Test
    void 지연은_발주_완료이면서_배송_완료_전에_배송_일시가_지났을_때만() {
        ShopOrder o = ordered();
        LocalDateTime deliveryAt = o.getDetails().deliveryAt();
        assertThat(o.isDelayed(deliveryAt.minusMinutes(1))).isFalse();
        assertThat(o.isDelayed(deliveryAt.plusMinutes(1))).isTrue();
        o.applyProgress(new OnurimProgress("ACCEPTED", NOW, null, NOW));
        assertThat(o.isDelayed(deliveryAt.plusMinutes(1))).isTrue();
        o.applyProgress(new OnurimProgress("DELIVERED", NOW, deliveryAt, deliveryAt));
        assertThat(o.isDelayed(deliveryAt.plusMinutes(1))).isFalse();
    }

    @Test
    void 운영자_진행_필터는_발주_실패_거절_취소_지연을_확인_필요로_묶는다() {
        ShopOrder waiting = ordered();
        LocalDateTime late = waiting.getDetails().deliveryAt().plusMinutes(1);
        LocalDateTime early = waiting.getDetails().deliveryAt().minusMinutes(1);
        assertThat(ShopOrderProgressFilter.WAITING.matches(waiting, early)).isTrue();
        assertThat(ShopOrderProgressFilter.ATTENTION.matches(waiting, early)).isFalse();
        assertThat(ShopOrderProgressFilter.DELAYED.matches(waiting, late)).isTrue();
        assertThat(ShopOrderProgressFilter.ATTENTION.matches(waiting, late)).isTrue();

        ShopOrder preparing = ordered();
        preparing.applyProgress(new OnurimProgress("ACCEPTED", NOW, null, NOW));
        assertThat(ShopOrderProgressFilter.PREPARING.matches(preparing, early)).isTrue();
        assertThat(ShopOrderProgressFilter.WAITING.matches(preparing, early)).isFalse();

        ShopOrder rejected = ordered();
        rejected.applyProgress(new OnurimProgress("REJECTED", null, null, NOW));
        assertThat(ShopOrderProgressFilter.REJECTED_OR_CANCELLED.matches(rejected, early)).isTrue();
        assertThat(ShopOrderProgressFilter.DELAYED.matches(rejected, late)).isFalse();
        assertThat(ShopOrderProgressFilter.ATTENTION.matches(rejected, early)).isTrue();

        ShopOrder delivered = ordered();
        delivered.applyProgress(new OnurimProgress("DELIVERED", NOW, NOW, NOW));
        for (ShopOrderProgressFilter f : ShopOrderProgressFilter.values()) {
            assertThat(f.matches(delivered, late)).as(f.name()).isFalse();
        }

        ShopOrder failed = place(List.of(ShopOrderItem.of(setting(1, 3, 60000L), 1)));
        failed.markPaid(NOW);
        failed.markAttemptFailed("거절", false, NOW, 12, java.time.Duration.ofMinutes(5));
        assertThat(ShopOrderProgressFilter.ATTENTION.matches(failed, early)).isTrue();
        assertThat(ShopOrderProgressFilter.WAITING.matches(failed, early)).isFalse();
    }

    // ── 수주거절은 끝이 아니다(#1070) ──

    @Test
    void 수주거절은_계속_조회하고_배송완료_취소만_멈춘다() {
        java.time.Duration minute = java.time.Duration.ofMinutes(1);
        assertThat(new OnurimProgress("REJECTED", null, null, NOW).needsRefresh(NOW.plusMinutes(1), minute)).isTrue();
        assertThat(new OnurimProgress("REJECTED", null, null, NOW).needsRefresh(NOW.plusSeconds(30), minute)).isFalse();
        assertThat(new OnurimProgress("PENDING", null, null, NOW).needsRefresh(NOW.plusMinutes(1), minute)).isTrue();
        assertThat(new OnurimProgress("DELIVERED", null, null, NOW).needsRefresh(NOW.plusDays(1), minute)).isFalse();
        assertThat(new OnurimProgress("CANCELLED", null, null, NOW).needsRefresh(NOW.plusDays(1), minute)).isFalse();
        assertThat(OnurimProgress.NONE.needsRefresh(NOW, minute)).isTrue();
    }

    @Test
    void 진행_중은_미확인_발주대기_수주완료뿐() {
        assertThat(OnurimProgress.NONE.isOpen()).isTrue();
        assertThat(new OnurimProgress("PENDING", null, null, NOW).isOpen()).isTrue();
        assertThat(new OnurimProgress("ACCEPTED", null, null, NOW).isOpen()).isTrue();
        for (String s : List.of("REJECTED", "CANCELLED", "DELIVERED")) {
            assertThat(new OnurimProgress(s, null, null, NOW).isOpen()).as(s).isFalse();
        }
    }

    @Test
    void 수주거절_주문은_수주사가_바뀌면_대기_수락_배송완료로_이어진다() {
        ShopOrder o = ordered();
        LocalDateTime later = o.getDetails().deliveryAt().plusMinutes(1);
        o.applyProgress(new OnurimProgress("REJECTED", null, null, NOW, "처음가게"));
        assertThat(o.needsProgressRefresh(NOW.plusMinutes(1), java.time.Duration.ofMinutes(1))).isTrue();
        assertThat(o.isDelayed(later)).isFalse();

        assertThat(o.applyProgress(new OnurimProgress("PENDING", null, null, NOW, "새가게"))).isTrue();
        assertThat(o.customerProgress()).isEqualTo(CustomerProgress.WAITING);
        assertThat(o.isDelayed(later)).isTrue();

        o.applyProgress(new OnurimProgress("ACCEPTED", NOW, null, NOW, "새가게"));
        assertThat(o.customerProgress()).isEqualTo(CustomerProgress.PREPARING);
        o.applyProgress(new OnurimProgress("DELIVERED", NOW, NOW, NOW, "새가게"));
        assertThat(o.customerProgress()).isEqualTo(CustomerProgress.DELIVERED);
        assertThat(o.needsProgressRefresh(NOW.plusDays(1), java.time.Duration.ofMinutes(1))).isFalse();
    }
}

package com.greenlink.shopcore.domain.order;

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

class ShopOrderTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 10, 0);

    private static BrandSaleSetting setting(long id, long vendor, Long salePrice) {
        return BrandSaleSetting.of(id, 1L, 100 + id, vendor, salePrice, true, "가게" + vendor, "상품" + id,
            null, 0, null, 50000, true, false, true, true, NOW);
    }

    private static ShopOrderDetails details(String ordererPhone, LocalDateTime deliveryAt) {
        return new ShopOrderDetails("홍길동", ordererPhone, "김철수", "010-9999-8888", "서울시 강남구", " 3층 ",
            deliveryAt, "축 발전", null);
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
            at, null, null), items, NOW, 30);
        assertThat(o.getDetails().receiverPhone()).isNull();

        assertCode(() -> ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", "123", "주소",
            null, at, null, null), items, NOW, 30), ShopErrorCode.ORDER_INFO_INVALID);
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
            at, null, null, null, null, null, "PARTY", null), items, NOW, 30), ShopErrorCode.ORDER_INFO_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "S-1", new ShopOrderDetails("홍", "01012345678", "유족", null, "주소", null,
            at, null, null, null, null, null, null, "가".repeat(501)), items, NOW, 30), ShopErrorCode.ORDER_INFO_INVALID);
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
            new ShopOrderDetails(" ", "01012345678", "김", "01012345678", "주소", null, at, null, null), items, NOW, 30),
            ShopErrorCode.ORDER_INFO_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "N",
            new ShopOrderDetails("홍", "01012345678", "김", "01012345678", "가".repeat(201), null, at, null, null), items, NOW, 30),
            ShopErrorCode.ORDER_INFO_INVALID);
        assertCode(() -> ShopOrder.place(1L, 7L, "N",
            new ShopOrderDetails("홍", "01012345678", "김", "01012345678", "주소", null, at, "가".repeat(101), null), items, NOW, 30),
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
}

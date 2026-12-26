package com.greenlink.shopcore.application.order.service;

import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.domain.order.model.DeliveryTimeType;
import com.greenlink.shopcore.domain.order.model.OrderChannel;
import com.greenlink.shopcore.domain.order.model.PaymentTerms;
import com.greenlink.shopcore.domain.order.model.ShopOrder;
import com.greenlink.shopcore.domain.order.model.ShopOrderDetails;
import com.greenlink.shopcore.domain.order.model.ShopOrderIntake;
import com.greenlink.shopcore.domain.order.model.ShopOrderItem;
import com.greenlink.shopcore.domain.salesetting.model.BrandSaleSetting;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 직원 접수 주문의 배송시간 형식을 온우림 표기로 보낸다(#1152, 온우림 발주 화면 규칙과 같게) */
class OnurimOrderRequestsTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 15, 0);
    private static final BrandSaleSetting SETTING = BrandSaleSetting.of(3L, 1L, 103L, 4L, 90000L, false, "가게",
        "근조 3단", null, 0, null, 50000, true, false, true, true, NOW);

    private static OnurimOrderRequest request(String eventKind, LocalDateTime at, DeliveryTimeType type, String custom) {
        return request(eventKind, at, type, custom, null, "더채플");
    }

    private static OnurimOrderRequest request(String eventKind, LocalDateTime at, DeliveryTimeType type, String custom,
                                              String address, String placeName) {
        ShopOrderDetails d = new ShopOrderDetails("한빛건설", "0255551234", "김현우", null, address, null, at, null, null,
            placeName, "서울", "강남구", eventKind, null);
        ShopOrderIntake in = new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, null, null, null,
            PaymentTerms.MONTHLY, 0, null, null, type, custom, null, null);
        ShopOrder o = ShopOrder.receive(1L, 7L, "S-1", d, List.of(ShopOrderItem.of(SETTING, 1, 90000L)), in, NOW);
        return OnurimOrderRequests.forStaff(o, "S-1", o.getItems());
    }

    @Test
    void 까지는_시각과_함께_보내고_결혼식이_아니면_즉시_발송() {
        OnurimOrderRequest r = request("FUNERAL", LocalDateTime.of(2026, 12, 10, 10, 30), DeliveryTimeType.BY, null);

        assertThat(r.deliveryTimeType()).isEqualTo("까지");
        assertThat(r.deliveryTimeHour()).isEqualTo("10");
        assertThat(r.deliveryTimeMinute()).isEqualTo("30");
        assertThat(r.deliveryTimeCustom()).isNull();
        assertThat(r.messageSchedule()).isEqualTo("immediate");
        assertThat(r.scheduledMessageHour()).isNull();
    }

    @Test
    void 예식은_예식_1시간_전_예약_발송() {
        OnurimOrderRequest r = request("WEDDING", LocalDateTime.of(2026, 12, 10, 14, 0), DeliveryTimeType.CEREMONY, null);

        assertThat(r.deliveryTimeType()).isEqualTo("예식");
        assertThat(r.deliveryTimeHour()).isEqualTo("14");
        assertThat(r.messageSchedule()).isEqualTo("scheduled");
        assertThat(r.scheduledMessageHour()).isEqualTo("13");
        assertThat(r.scheduledMessageMinute()).isEqualTo("00");
    }

    @Test
    void 결혼식이_아니어도_예식이면_온우림_화면처럼_예약_발송() {
        OnurimOrderRequest r = request("OTHER", LocalDateTime.of(2026, 12, 10, 14, 30), DeliveryTimeType.CEREMONY, null);

        assertThat(r.messageSchedule()).isEqualTo("scheduled");
        assertThat(r.scheduledMessageHour()).isEqualTo("13");
        assertThat(r.scheduledMessageMinute()).isEqualTo("30");
    }

    @Test
    void 결혼식인데_까지면_지금처럼_배송_30분_전() {
        OnurimOrderRequest r = request("WEDDING", LocalDateTime.of(2026, 12, 10, 12, 30), DeliveryTimeType.BY, null);

        assertThat(r.scheduledMessageHour()).isEqualTo("12");
        assertThat(r.scheduledMessageMinute()).isEqualTo("00");
    }

    @Test
    void 예식이_자정_직후면_예약은_그날_0시() {
        OnurimOrderRequest r = request("WEDDING", LocalDateTime.of(2026, 12, 10, 0, 30), DeliveryTimeType.CEREMONY, null);

        assertThat(r.scheduledMessageHour()).isEqualTo("00");
        assertThat(r.scheduledMessageMinute()).isEqualTo("00");
    }

    @Test
    void 행사는_시각과_함께_보낸다() {
        OnurimOrderRequest r = request("OTHER", LocalDateTime.of(2026, 12, 10, 15, 0), DeliveryTimeType.EVENT, null);

        assertThat(r.deliveryTimeType()).isEqualTo("행사");
        assertThat(r.deliveryTimeHour()).isEqualTo("15");
        assertThat(r.messageSchedule()).isEqualTo("immediate");
    }

    @Test
    void 시간이내는_시각_없이_보낸다() {
        OnurimOrderRequest r = request("FUNERAL", LocalDateTime.of(2026, 12, 10, 10, 0), DeliveryTimeType.WITHIN_3H, null);

        assertThat(r.deliveryDate()).isEqualTo("2026-12-10");
        assertThat(r.deliveryTimeType()).isEqualTo("3시간이내");
        assertThat(r.deliveryTimeHour()).isEmpty();
        assertThat(r.deliveryTimeMinute()).isEmpty();
    }

    @Test
    void 직접입력은_문구를_보낸다() {
        OnurimOrderRequest r = request("FUNERAL", LocalDateTime.of(2026, 12, 10, 10, 0), DeliveryTimeType.CUSTOM, "오후 3시 전 도착");

        assertThat(r.deliveryTimeType()).isEqualTo("직접입력");
        assertThat(r.deliveryTimeCustom()).isEqualTo("오후 3시 전 도착");
        assertThat(r.deliveryTimeHour()).isEmpty();
    }

    @Test
    void 배송지_한_칸은_온우림_주소로_보낸다() {
        OnurimOrderRequest r = request("FUNERAL", LocalDateTime.of(2026, 12, 10, 10, 0), DeliveryTimeType.BY, null,
            "서울 강남구 성모병원", null);

        assertThat(r.address()).isEqualTo("서울 강남구 성모병원");
        assertThat(r.placeName()).isEmpty();
    }

    @Test
    void 장소명만_있는_예전_주문은_장소명을_주소로_보낸다() {
        OnurimOrderRequest r = request("FUNERAL", LocalDateTime.of(2026, 12, 10, 10, 0), DeliveryTimeType.BY, null,
            null, "더채플");

        assertThat(r.address()).isEqualTo("더채플");
        assertThat(r.placeName()).isEmpty();
    }

    @Test
    void 장소명과_주소가_둘_다_있는_예전_주문은_그대로_보낸다() {
        OnurimOrderRequest r = request("FUNERAL", LocalDateTime.of(2026, 12, 10, 10, 0), DeliveryTimeType.BY, null,
            "서울 강남구 테헤란로 1", "더채플");

        assertThat(r.address()).isEqualTo("서울 강남구 테헤란로 1");
        assertThat(r.placeName()).isEqualTo("더채플");
    }

    @Test
    void AI_flower_주문을_배송지_한_칸으로_고쳐도_다시_보낼_수_있다() {
        ShopOrderDetails d = new ShopOrderDetails("한빛건설", "0255551234", "김현우", null, "서울 강남구 성모병원", null,
            LocalDateTime.of(2026, 12, 10, 10, 0), null, null, null, "서울", "강남구", "FUNERAL", null);
        ShopOrderIntake in = new ShopOrderIntake(OrderChannel.PHONE, 10L, "김직원", null, null, null, null,
            PaymentTerms.MONTHLY, 0, null, null, DeliveryTimeType.BY, null, null, null);
        ShopOrder o = ShopOrder.receive(1L, 7L, "S-2", d, List.of(ShopOrderItem.of(SETTING, 1, 90000L)), in, NOW);

        OnurimOrderRequest r = OnurimOrderRequests.forAiFlower(o);

        assertThat(r.address()).isEqualTo("서울 강남구 성모병원");
        assertThat(r.placeName()).isEmpty();
    }
}

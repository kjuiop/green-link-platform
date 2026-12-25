package com.greenlink.core.application.order.service;

import com.greenlink.core.domain.sms.model.SmsMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** #1162 문자 상태는 고객 배송완료 문자(DELIVERY)만 본다 — 수주사 알림(ORDER_NOTIFY)은 세지 않는다. */
class OrderMessageStatusTest {

    private static SmsMessage notifySuccess() {
        SmsMessage m = SmsMessage.createNotification(1L, "01011112222", "신규 발주 알림");
        m.markSuccess("n-1", "2026-12-24 09:00:00");
        return m;
    }

    private static SmsMessage deliveryFail() {
        return SmsMessage.create(1L, "01033334444", "배송 완료", "https://img/1.jpg");
    }

    private static SmsMessage alimtalkSuccess() {
        SmsMessage m = SmsMessage.createAlimtalk(1L, "01033334444", "TPL");
        m.markSuccess("a-1", "2026-12-25 15:00:00");
        return m;
    }

    @Test
    @DisplayName("문자가 없으면 NONE")
    void none() {
        assertThat(OrderService.messageInfoOf(List.of())).isEqualTo(new OrderService.MessageInfo("NONE", null));
    }

    @Test
    @DisplayName("수주사 알림만 성공한 주문은 NONE — 배송완료 전 '발송'으로 보이지 않는다")
    void notifyOnlyIsNone() {
        assertThat(OrderService.messageInfoOf(List.of(notifySuccess())))
                .isEqualTo(new OrderService.MessageInfo("NONE", null));
    }

    @Test
    @DisplayName("수주사 알림 성공 + 배송완료 문자 실패만 있으면 FAIL")
    void notifySuccessDeliveryFailIsFail() {
        assertThat(OrderService.messageInfoOf(List.of(notifySuccess(), deliveryFail())))
                .isEqualTo(new OrderService.MessageInfo("FAIL", null));
    }

    @Test
    @DisplayName("배송완료 알림톡 성공이면 SENT, 시각은 수주사 알림이 아니라 배송완료 문자 시각")
    void deliverySuccessIsSentWithDeliveryTime() {
        assertThat(OrderService.messageInfoOf(List.of(notifySuccess(), deliveryFail(), alimtalkSuccess())))
                .isEqualTo(new OrderService.MessageInfo("SENT", "2026-12-25 15:00:00"));
    }
}

package com.greenlink.shop.adapter.out.payment;

import com.greenlink.shopcore.application.payment.port.PaymentGatewayException;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TossPaymentGatewayTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final SiteSettingQuery siteSettings = mock(SiteSettingQuery.class);
    private final HttpClient http = mock(HttpClient.class);
    private final TossPaymentGateway gateway = new TossPaymentGateway(siteSettings, http, "https://toss.test");

    @SuppressWarnings("unchecked")
    private void responds(int status, String body) throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
    }

    @Test
    void 승인은_시크릿키_인증과_멱등키로_부르고_응답을_읽는다() throws Exception {
        when(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).thenReturn(Optional.of("test_gsk_abc"));
        responds(200, """
            {"paymentKey":"pk_1","orderId":"S-1","method":"간편결제","totalAmount":120000,
             "approvedAt":"2026-12-07T10:00:05+09:00"}""");

        var approval = gateway.confirm("pk_1", "S-1", 120000);

        assertThat(approval.method()).isEqualTo("간편결제");
        assertThat(approval.totalAmount()).isEqualTo(120000);
        assertThat(approval.orderId()).isEqualTo("S-1");
        assertThat(approval.approvedAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 10, 0, 5));
        ArgumentCaptor<HttpRequest> request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).send(request.capture(), any());
        assertThat(request.getValue().uri().toString()).isEqualTo("https://toss.test/v1/payments/confirm");
        assertThat(request.getValue().headers().firstValue("Authorization")).contains(TossSecretKeyTester.basic("test_gsk_abc"));
        assertThat(request.getValue().headers().firstValue("Idempotency-Key")).contains("confirm-S-1");
    }

    @Test
    void 키가_없으면_부르지_않고_실패() {
        when(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> gateway.confirm("pk_1", "S-1", 1000))
            .isInstanceOfSatisfying(PaymentGatewayException.class, e -> assertThat(e.customerMessage()).isNull());
    }

    @Test
    void 카드_거절은_토스_문구를_고객_문구로_키_오류와_장애는_감춘다() throws Exception {
        when(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).thenReturn(Optional.of("test_gsk_abc"));
        responds(400, "{\"code\":\"REJECT_CARD_PAYMENT\",\"message\":\"한도초과 혹은 잔액부족으로 결제에 실패했습니다.\"}");
        assertThatThrownBy(() -> gateway.confirm("pk_1", "S-1", 1000))
            .isInstanceOfSatisfying(PaymentGatewayException.class, e -> {
                assertThat(e.code()).isEqualTo("REJECT_CARD_PAYMENT");
                assertThat(e.customerMessage()).contains("한도초과");
            });

        assertThat(TossPaymentGateway.error(401, JSON.readTree("{\"code\":\"UNAUTHORIZED_KEY\",\"message\":\"인증되지 않은 시크릿 키\"}"))
            .customerMessage()).isNull();
        assertThat(TossPaymentGateway.error(500, JSON.readTree("{\"code\":\"FAILED_INTERNAL_SYSTEM_PROCESSING\",\"message\":\"x\"}"))
            .customerMessage()).isNull();
        assertThat(TossPaymentGateway.error(400, JSON.readTree("{}")).code()).isEqualTo("HTTP_400");
    }

    @Test
    void 취소는_결제_키_경로와_취소_멱등키() throws Exception {
        when(siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY)).thenReturn(Optional.of("test_gsk_abc"));
        responds(200, "{}");
        gateway.cancel("pk_1", "결제 기한 경과");
        ArgumentCaptor<HttpRequest> request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).send(request.capture(), any());
        assertThat(request.getValue().uri().getPath()).isEqualTo("/v1/payments/pk_1/cancel");
        assertThat(request.getValue().headers().firstValue("Idempotency-Key")).contains("cancel-pk_1");
    }
}

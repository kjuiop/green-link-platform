package com.greenlink.shop.adapter.out.payment;

import com.greenlink.shopcore.application.payment.dto.PaymentApproval;
import com.greenlink.shopcore.application.payment.port.PaymentGateway;
import com.greenlink.shopcore.application.payment.port.PaymentGatewayException;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 토스페이먼츠 결제 API. 시크릿 키는 사이트 설정에서 매번 읽는다(테스트 → 운영 키 교체에 재시작 불필요).
 * 같은 요청을 다시 보내도 한 번만 처리되도록 Idempotency-Key 를 붙인다(응답을 놓쳐 다시 승인 요청해도 같은 결과).
 */
@Component
class TossPaymentGateway implements PaymentGateway {

    static final String BASE_URL = "https://api.tosspayments.com";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    /** 승인은 카드사 응답까지 기다린다(토스 안내: 넉넉한 타임아웃) */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final SiteSettingQuery siteSettings;
    private final HttpClient http;
    private final String baseUrl;

    @Autowired
    TossPaymentGateway(SiteSettingQuery siteSettings) {
        this(siteSettings, HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(), BASE_URL);
    }

    TossPaymentGateway(SiteSettingQuery siteSettings, HttpClient http, String baseUrl) {
        this.siteSettings = siteSettings;
        this.http = http;
        this.baseUrl = baseUrl;
    }

    @Override
    public PaymentApproval confirm(String paymentKey, String orderId, long amount) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("paymentKey", paymentKey);
        body.put("orderId", orderId);
        body.put("amount", amount);
        JsonNode res = post("/v1/payments/confirm", body, "confirm-" + orderId);
        return new PaymentApproval(res.path("paymentKey").asString(paymentKey), res.path("orderId").asString(""),
            text(res, "method"), res.path("totalAmount").asLong(-1), approvedAt(text(res, "approvedAt")));
    }

    @Override
    public void cancel(String paymentKey, String reason) {
        post("/v1/payments/" + paymentKey + "/cancel", Map.of("cancelReason", reason), "cancel-" + paymentKey);
    }

    private JsonNode post(String path, Map<String, ?> body, String idempotencyKey) {
        String secretKey = siteSettings.value(SiteSettingKey.TOSS_SECRET_KEY).orElse("");
        if (secretKey.isBlank()) {
            throw new PaymentGatewayException("NOT_CONFIGURED", null, "toss secret key not set");
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
            .header("Authorization", TossSecretKeyTester.basic(secretKey))
            .header("Content-Type", "application/json")
            .header("Idempotency-Key", idempotencyKey)
            .timeout(READ_TIMEOUT)
            .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
            .build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PaymentGatewayException("NETWORK", null, "interrupted");
        } catch (Exception e) {
            throw new PaymentGatewayException("NETWORK", null, e.getClass().getSimpleName());
        }
        JsonNode json = readJson(response.body());
        if (response.statusCode() / 100 == 2) {
            return json;
        }
        throw error(response.statusCode(), json);
    }

    /** 토스 오류 {code, message}. 카드 거절·한도 초과처럼 고객이 알아야 하는 사유만 고객 문구로 쓴다 */
    static PaymentGatewayException error(int status, JsonNode json) {
        String code = text(json, "code");
        String message = text(json, "message");
        boolean ours = status == 401 || status >= 500 || code == null || code.contains("KEY")
            || code.startsWith("UNAUTHORIZED") || code.startsWith("FORBIDDEN");
        return new PaymentGatewayException(code == null ? "HTTP_" + status : code, ours ? null : message,
            "status=" + status);
    }

    static LocalDateTime approvedAt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value).atZoneSameInstant(KST).toLocalDateTime();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static JsonNode readJson(String body) {
        try {
            return JSON.readTree(body == null || body.isBlank() ? "{}" : body);
        } catch (RuntimeException e) {
            return JSON.readTree("{}");
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asString();
    }
}

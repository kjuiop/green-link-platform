package com.greenlink.shop.adapter.out.payment;

import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult;
import com.greenlink.shopcore.application.sitesetting.port.SiteSettingTester;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * 사이트 설정 [연결 확인]: 저장된 토스 시크릿 키로 없는 주문번호의 결제를 조회한다.
 * 키가 맞으면 404(결제 없음), 틀리면 401 — 결제·취소는 일어나지 않는다.
 */
@Component
class TossSecretKeyTester implements SiteSettingTester {

    static final String CHECK_URL = "https://api.tosspayments.com/v1/payments/orders/onurim-key-check";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient http;

    @Autowired
    TossSecretKeyTester() {
        this(HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
    }

    TossSecretKeyTester(HttpClient http) {
        this.http = http;
    }

    @Override
    public SiteSettingKey key() {
        return SiteSettingKey.TOSS_SECRET_KEY;
    }

    @Override
    public SiteSettingTestResult test(String value) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(CHECK_URL))
                .header("Authorization", basic(value))
                .timeout(TIMEOUT)
                .GET()
                .build();
            return result(http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode(), value);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new SiteSettingTestResult(false, "토스 응답이 없어요. 잠시 후 다시 확인해 주세요.");
        } catch (Exception e) {
            return new SiteSettingTestResult(false, "토스에 연결하지 못했어요. 잠시 후 다시 확인해 주세요.");
        }
    }

    /** 토스 API 인증: "시크릿키:" 를 base64 로 */
    static String basic(String secretKey) {
        return "Basic " + Base64.getEncoder().encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));
    }

    static SiteSettingTestResult result(int status, String secretKey) {
        boolean live = secretKey != null && secretKey.startsWith("live_");
        return switch (status) {
            case 200, 404 -> new SiteSettingTestResult(true, live
                ? "연결됐어요. 운영 키예요 — 실제 결제가 일어나요."
                : "연결됐어요. 테스트 키예요 — 실제 돈은 나가지 않아요.");
            case 401 -> new SiteSettingTestResult(false, "키가 올바르지 않아요. 결제위젯 연동 시크릿 키인지 확인해 주세요.");
            case 403 -> new SiteSettingTestResult(false, "이 키로는 조회 권한이 없어요. 토스 상점 계약 상태를 확인해 주세요.");
            case 429 -> new SiteSettingTestResult(false, "토스 요청 한도를 넘었어요. 잠시 후 다시 확인해 주세요.");
            default -> new SiteSettingTestResult(false, "토스 응답이 올바르지 않아요 (" + status + ").");
        };
    }
}

package com.greenlink.shop.adapter.out.onurim;

import com.greenlink.shopcore.application.phoneverification.port.VerificationSmsSender;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/** 온우림 POST /internal/shop/verification-sms. 실패(연결·4xx·5xx)는 그대로 예외로 올린다. */
@Component
public class OnurimVerificationSmsClient implements VerificationSmsSender {

    private static final String SECRET_HEADER = "X-Internal-Secret";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    // 바로빌 응답을 기다리므로 주문보다 짧지 않게
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final RestClient restClient;
    private final String secret;

    @Autowired
    public OnurimVerificationSmsClient(@Value("${shop.identity.base-url:}") String baseUrl,
                                       @Value("${shop.identity.secret:}") String secret) {
        this(buildClient(baseUrl), secret);
    }

    OnurimVerificationSmsClient(RestClient restClient, String secret) {
        this.restClient = restClient;
        this.secret = secret;
    }

    private static RestClient buildClient(String baseUrl) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        factory.setReadTimeout(READ_TIMEOUT);
        RestClient.Builder builder = RestClient.builder().requestFactory(factory);
        if (baseUrl != null && !baseUrl.isBlank()) {
            builder.baseUrl(baseUrl);
        }
        return builder.build();
    }

    @Override
    public void send(String brandName, String phone, String code) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("shop.identity.secret 미설정");
        }
        restClient.post()
            .uri("/internal/shop/verification-sms")
            .header(SECRET_HEADER, secret)
            .contentType(MediaType.APPLICATION_JSON)
            .body(new Body(brandName, phone, code))
            .retrieve()
            .toBodilessEntity();
    }

    record Body(String brandName, String phone, String code) {}
}

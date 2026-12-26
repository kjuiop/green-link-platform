package com.greenlink.shop.adapter.out.onurim;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.json.JsonMapper;
import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 온우림 POST /internal/shop/orders. 4xx(429 제외)는 다시 해도 같은 결과라 retryable=false,
 * 연결 실패·5xx·429 는 retryable=true. 같은 externalRef 는 온우림이 한 번만 만들어 다시 보내도 안전하다.
 */
@Component
public class OnurimOrderClient implements OnurimOrderGateway {

    private static final String SECRET_HEADER = "X-Internal-Secret";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient restClient;
    private final String secret;

    @Autowired
    public OnurimOrderClient(@Value("${shop.identity.base-url:}") String baseUrl,
                             @Value("${shop.identity.secret:}") String secret) {
        this(buildClient(baseUrl), secret);
    }

    OnurimOrderClient(RestClient restClient, String secret) {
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
    public Placed place(OnurimOrderRequest request) {
        if (secret == null || secret.isBlank()) {
            throw new OnurimOrderException(true, null, "shop.identity.secret 미설정");
        }
        try {
            ResultBody body = restClient.post()
                .uri("/internal/shop/orders")
                .header(SECRET_HEADER, secret)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ResultBody.class);
            if (body == null || body.orderId() == null) {
                throw new OnurimOrderException(true, null, "빈 응답");
            }
            return new Placed(body.orderId(), body.orderNumber());
        } catch (OnurimOrderException e) {
            throw e;
        } catch (RestClientResponseException e) {
            throw fromResponse(e.getStatusCode(), e.getResponseBodyAsString());
        } catch (RuntimeException e) {
            throw new OnurimOrderException(true, null, e.getClass().getSimpleName());
        }
    }

    @Override
    public java.util.Optional<Status> status(String externalRef) {
        if (secret == null || secret.isBlank()) {
            throw new OnurimOrderException(true, null, "shop.identity.secret 미설정");
        }
        try {
            StatusBody body = restClient.get()
                .uri("/internal/shop/orders/{externalRef}", externalRef)
                .header(SECRET_HEADER, secret)
                .retrieve()
                .body(StatusBody.class);
            if (body == null || body.status() == null) {
                throw new OnurimOrderException(true, null, "빈 응답");
            }
            return java.util.Optional.of(new Status(body.status(), parseTime(body.acceptedAt()), parseTime(body.completedAt()),
                body.vendorCompanyName()));
        } catch (OnurimOrderException e) {
            throw e;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return java.util.Optional.empty();
            }
            throw fromResponse(e.getStatusCode(), e.getResponseBodyAsString());
        } catch (RuntimeException e) {
            throw new OnurimOrderException(true, null, e.getClass().getSimpleName());
        }
    }

    @Override
    public java.util.List<DeliveryPhoto> photos(String externalRef) {
        requireSecret();
        try {
            PhotoBody[] body = restClient.get()
                .uri("/internal/shop/orders/{externalRef}/photos", externalRef)
                .header(SECRET_HEADER, secret)
                .retrieve()
                .body(PhotoBody[].class);
            if (body == null) {
                return java.util.List.of();
            }
            return java.util.Arrays.stream(body)
                .map(p -> new DeliveryPhoto(p.id(), p.photoUrl(), p.photoType(), Boolean.TRUE.equals(p.sendToCustomer()),
                    parseTime(p.uploadedAt())))
                .toList();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return java.util.List.of();
            }
            throw fromResponse(e.getStatusCode(), e.getResponseBodyAsString());
        } catch (RuntimeException e) {
            throw new OnurimOrderException(true, null, e.getClass().getSimpleName());
        }
    }

    @Override
    public java.util.List<VendorCandidate> vendorCandidates(String externalRef, String sido, String sigungu) {
        requireSecret();
        try {
            VendorCandidate[] body = restClient.get()
                .uri(b -> b.path("/internal/shop/orders/{externalRef}/vendor-candidates")
                    .queryParamIfPresent("sido", java.util.Optional.ofNullable(sido))
                    .queryParamIfPresent("sigungu", java.util.Optional.ofNullable(sigungu))
                    .build(externalRef))
                .header(SECRET_HEADER, secret)
                .retrieve()
                .body(VendorCandidate[].class);
            return body == null ? java.util.List.of() : java.util.List.of(body);
        } catch (RestClientResponseException e) {
            throw fromResponse(e.getStatusCode(), e.getResponseBodyAsString());
        } catch (RuntimeException e) {
            throw new OnurimOrderException(true, null, e.getClass().getSimpleName());
        }
    }

    @Override
    public void reassign(String externalRef, Long vendorCompanyId, long expectedTotalAmount, String sido, String sigungu) {
        requireSecret();
        try {
            restClient.post()
                .uri("/internal/shop/orders/{externalRef}/reassign", externalRef)
                .header(SECRET_HEADER, secret)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ReassignBody(vendorCompanyId, expectedTotalAmount, sido, sigungu))
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw fromResponse(e.getStatusCode(), e.getResponseBodyAsString());
        } catch (RuntimeException e) {
            throw new OnurimOrderException(true, null, e.getClass().getSimpleName());
        }
    }

    @Override
    public void updateDelivery(String externalRef, String address, String addressDetail, String placeName,
                               Long actorAdminId) {
        requireSecret();
        try {
            restClient.put()
                .uri("/internal/shop/orders/{externalRef}/delivery", externalRef)
                .header(SECRET_HEADER, secret)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryBody(address, addressDetail, placeName, actorAdminId))
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw fromResponse(e.getStatusCode(), e.getResponseBodyAsString());
        } catch (RuntimeException e) {
            throw new OnurimOrderException(true, null, e.getClass().getSimpleName());
        }
    }

    private void requireSecret() {
        if (secret == null || secret.isBlank()) {
            throw new OnurimOrderException(true, null, "shop.identity.secret 미설정");
        }
    }

    record DeliveryBody(String address, String addressDetail, String placeName, Long actorAdminId) {}

    record ReassignBody(Long vendorCompanyId, long expectedTotalAmount, String sido, String sigungu) {}

    /** 온우림 시각 문자열(ISO, 초·소수점 유무 무관). 읽지 못하면 null. */
    static java.time.LocalDateTime parseTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return java.time.LocalDateTime.parse(raw.trim().replace(' ', 'T')).withNano(0);
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    static OnurimOrderException fromResponse(HttpStatusCode status, String body) {
        ErrorBody error = parse(body);
        String code = error == null ? null : error.code();
        String message = error != null && error.message() != null ? error.message() : "HTTP " + status.value();
        boolean retryable = status.is5xxServerError() || status.value() == 429;
        return new OnurimOrderException(retryable, code, message);
    }

    private static ErrorBody parse(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(body, ErrorBody.class);
        } catch (Exception e) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ResultBody(Long orderId, String orderNumber, String status, Long totalAmount, Boolean alreadyExisted) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record StatusBody(String status, String vendorCompanyName, String acceptedAt, String completedAt) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PhotoBody(Long id, String photoUrl, String photoType, Boolean sendToCustomer, String uploadedAt) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ErrorBody(String code, String message) {}
}

package com.greenlink.shop.adapter.out.onurim;

import com.greenlink.shopcore.application.order.dto.OnurimOrderRequest;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway;
import com.greenlink.shopcore.application.order.port.OnurimOrderGateway.OnurimOrderException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OnurimOrderClientTest {

    private static final String URL = "http://onurim/internal/shop/orders";

    private MockRestServiceServer server;
    private OnurimOrderClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://onurim");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OnurimOrderClient(builder.build(), "s3cret");
    }

    private static OnurimOrderRequest request() {
        return new OnurimOrderRequest("S-20261205-ABC234", 7L, 3L, List.of(new OnurimOrderRequest.Item(10L, 1)), 50000L,
            "서울특별시", "강남구", "2026-12-06", "까지", "12", "30", null, "서울 강남구 1", null, "결혼식", "가상웨딩홀",
            "홍길동", "축 결혼", "홍길동", "010-1234-5678", "혼주", "", true, false, "scheduled", "12", "00", null);
    }

    @Test
    void 성공하면_온우림_주문_ID와_번호를_돌려주고_시크릿과_본문을_보낸다() {
        server.expect(requestTo(URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("X-Internal-Secret", "s3cret"))
            .andExpect(jsonPath("$.externalRef").value("S-20261205-ABC234"))
            .andExpect(jsonPath("$.messageSchedule").value("scheduled"))
            .andExpect(jsonPath("$.recipientPhone").value(""))
            .andRespond(withSuccess("{\"orderId\":500,\"orderNumber\":\"DF-1\",\"status\":\"PENDING\",\"x\":1}",
                MediaType.APPLICATION_JSON));

        OnurimOrderGateway.Placed placed = client.place(request());

        assertThat(placed.orderId()).isEqualTo(500L);
        assertThat(placed.orderNumber()).isEqualTo("DF-1");
        server.verify();
    }

    @Test
    void 거절_4xx는_다시_시도하지_않고_오류_코드를_넘긴다() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON)
            .body("{\"code\":\"SHOPSVC_003\",\"message\":\"상품 금액이 변경되었습니다.\"}"));

        OnurimOrderException e = catchThrowableOfType(OnurimOrderException.class, () -> client.place(request()));

        assertThat(e.isRetryable()).isFalse();
        assertThat(e.getCode()).isEqualTo("SHOPSVC_003");
        assertThat(e.getMessage()).isEqualTo("상품 금액이 변경되었습니다.");
    }

    @Test
    void 온우림_장애_429_연결_실패는_다시_시도한다() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).body("oops"));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo(URL)).andRespond(withException(new IOException("connection refused")));

        for (int i = 0; i < 3; i++) {
            OnurimOrderException e = catchThrowableOfType(OnurimOrderException.class, () -> client.place(request()));
            assertThat(e.isRetryable()).isTrue();
        }
    }

    @Test
    void 시크릿이_없으면_호출하지_않고_다시_시도_대상으로_둔다() {
        OnurimOrderClient noSecret = new OnurimOrderClient(RestClient.builder().build(), "");

        OnurimOrderException e = catchThrowableOfType(OnurimOrderException.class, () -> noSecret.place(request()));

        assertThat(e.isRetryable()).isTrue();
    }

    @Test
    void 진행_상태를_가져오고_시각을_읽는다_연결이_없으면_empty() {
        server.expect(requestTo(URL + "/S-1"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("X-Internal-Secret", "s3cret"))
            .andRespond(withSuccess("{\"orderId\":500,\"status\":\"ACCEPTED\",\"acceptedAt\":\"2026-12-05T10:15:30.123\","
                + "\"completedAt\":null,\"vendorCompanyName\":\"가게\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL + "/S-2")).andRespond(withStatus(HttpStatus.NOT_FOUND)
            .contentType(MediaType.APPLICATION_JSON).body("{\"code\":\"SHOPSVC_004\",\"message\":\"없음\"}"));
        server.expect(requestTo(URL + "/S-3")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        var s = client.status("S-1").orElseThrow();
        assertThat(s.status()).isEqualTo("ACCEPTED");
        assertThat(s.acceptedAt()).isEqualTo(java.time.LocalDateTime.of(2026, 12, 5, 10, 15, 30));
        assertThat(s.completedAt()).isNull();
        assertThat(client.status("S-2")).isEmpty();
        assertThat(catchThrowableOfType(OnurimOrderException.class, () -> client.status("S-3")).isRetryable()).isTrue();
        assertThat(OnurimOrderClient.parseTime("이상한 값")).isNull();
    }

    @Test
    void 배송사진을_가져오고_연결이_없으면_빈_목록() {
        server.expect(requestTo(URL + "/S-1/photos"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("X-Internal-Secret", "s3cret"))
            .andRespond(withSuccess("[{\"id\":3,\"photoUrl\":\"https://b/a.jpg\",\"photoType\":\"SITE\","
                + "\"sendToCustomer\":true,\"uploadedAt\":\"2026-12-11 10:00:05\",\"x\":1}]", MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL + "/S-2/photos")).andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo(URL + "/S-3/photos")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        var photos = client.photos("S-1");
        assertThat(photos).hasSize(1);
        assertThat(photos.get(0).url()).isEqualTo("https://b/a.jpg");
        assertThat(photos.get(0).sentToCustomer()).isTrue();
        assertThat(photos.get(0).uploadedAt()).isEqualTo(java.time.LocalDateTime.of(2026, 12, 11, 10, 0, 5));
        assertThat(client.photos("S-2")).isEmpty();
        assertThat(catchThrowableOfType(OnurimOrderException.class, () -> client.photos("S-3")).isRetryable()).isTrue();
    }

    @Test
    void 배송지_수정은_PUT으로_시크릿과_본문을_보내고_배송완료_거절은_오류_코드를_넘긴다() {
        server.expect(requestTo(URL + "/S-1/delivery"))
            .andExpect(method(HttpMethod.PUT))
            .andExpect(header("X-Internal-Secret", "s3cret"))
            .andExpect(jsonPath("$.address").value("서울 서초구 강남성모병원"))
            .andExpect(jsonPath("$.addressDetail").value("3호실"))
            .andExpect(jsonPath("$.placeName").value(""))
            .andExpect(jsonPath("$.actorAdminId").value(21))
            .andRespond(withSuccess("{\"orderId\":500}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL + "/S-2/delivery")).andRespond(withStatus(HttpStatus.CONFLICT)
            .contentType(MediaType.APPLICATION_JSON).body("{\"code\":\"SHOPSVC_009\",\"message\":\"배송완료\"}"));

        client.updateDelivery("S-1", "서울 서초구 강남성모병원", "3호실", "", 21L);
        OnurimOrderException e = catchThrowableOfType(OnurimOrderException.class,
            () -> client.updateDelivery("S-2", "서울", null, "", null));

        assertThat(e.getCode()).isEqualTo("SHOPSVC_009");
        assertThat(e.isRetryable()).isFalse();
        server.verify();
    }
}

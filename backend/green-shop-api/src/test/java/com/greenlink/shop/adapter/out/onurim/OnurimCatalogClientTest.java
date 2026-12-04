package com.greenlink.shop.adapter.out.onurim;

import com.greenlink.shopcore.application.salesetting.dto.CatalogSnapshot;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OnurimCatalogClientTest {

    private static final String BASE = "http://onurim";
    private static final String VENDORS = "[{\"companyId\":3,\"companyName\":\"가게A\",\"available\":true,"
        + "\"regions\":[{\"sido\":\"서울특별시\",\"sigungu\":\"강남구\"},null],\"extra\":1}]";

    private MockRestServiceServer server;
    private OnurimCatalogClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OnurimCatalogClient(builder.build(), "s3cret");
    }

    private static String page(String items, String next) {
        return "{\"items\":[" + items + "],\"nextAfterId\":" + next + "}";
    }

    private static String item(long id) {
        return "{\"productId\":" + id + ",\"vendorCompanyId\":3,\"name\":\"상품" + id + "\",\"price\":53000,"
            + "\"enabled\":true,\"deleted\":false,\"vendorAvailable\":true,\"category\":\"MEMORIAL\","
            + "\"sortOrder\":1,\"memo\":null}";
    }

    @Test
    void 커서가_끝날_때까지_페이지를_이어_받고_시크릿_헤더를_보낸다() {
        server.expect(requestTo(BASE + "/internal/shop/catalog/vendors"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("X-Internal-Secret", "s3cret"))
            .andRespond(withSuccess(VENDORS, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/internal/shop/catalog/products?afterId=0&size=500"))
            .andExpect(header("X-Internal-Secret", "s3cret"))
            .andRespond(withSuccess(page(item(10) + "," + item(11), "11"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/internal/shop/catalog/products?afterId=11&size=500"))
            .andRespond(withSuccess(page(item(12), "null"), MediaType.APPLICATION_JSON));

        CatalogSnapshot snapshot = client.fetchSnapshot();

        assertThat(snapshot.vendors()).hasSize(1);
        assertThat(snapshot.vendors().get(0).name()).isEqualTo("가게A");
        assertThat(snapshot.vendors().get(0).regions()).containsExactly(new CatalogSnapshot.Region("서울특별시", "강남구"));
        assertThat(snapshot.products()).extracting(CatalogSnapshot.Product::productId).containsExactly(10L, 11L, 12L);
        server.verify();
    }

    @Test
    void 호출이_실패하면_카탈로그_사용_불가_오류다() {
        server.expect(requestTo(BASE + "/internal/shop/catalog/vendors"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertUnavailable(client);
    }

    @Test
    void 중간_페이지가_실패해도_부분_결과를_돌려주지_않는다() {
        server.expect(requestTo(BASE + "/internal/shop/catalog/vendors"))
            .andRespond(withSuccess(VENDORS, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/internal/shop/catalog/products?afterId=0&size=500"))
            .andRespond(withSuccess(page(item(10), "10"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/internal/shop/catalog/products?afterId=10&size=500"))
            .andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertUnavailable(client);
    }

    @Test
    void 커서가_진행되지_않으면_무한_반복하지_않고_실패한다() {
        server.expect(requestTo(BASE + "/internal/shop/catalog/vendors"))
            .andRespond(withSuccess(VENDORS, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/internal/shop/catalog/products?afterId=0&size=500"))
            .andRespond(withSuccess(page(item(10), "0"), MediaType.APPLICATION_JSON));

        assertUnavailable(client);
    }

    @Test
    void 시크릿이_없으면_호출하지_않고_실패한다() {
        OnurimCatalogClient noSecret = new OnurimCatalogClient(RestClient.builder().baseUrl(BASE).build(), " ");

        assertUnavailable(noSecret);
    }

    private static void assertUnavailable(OnurimCatalogClient target) {
        assertThatThrownBy(target::fetchSnapshot).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.SALE_SETTING_CATALOG_UNAVAILABLE));
    }
}

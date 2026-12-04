package com.greenlink.shop.adapter.out.onurim;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.greenlink.shopcore.application.salesetting.dto.CatalogSnapshot;
import com.greenlink.shopcore.application.salesetting.port.OnurimCatalogGateway;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class OnurimCatalogClient implements OnurimCatalogGateway {

    private static final Logger log = LoggerFactory.getLogger(OnurimCatalogClient.class);
    private static final String SECRET_HEADER = "X-Internal-Secret";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int PAGE_SIZE = 500;
    private static final int MAX_PAGES = 1_000;

    private final RestClient restClient;
    private final String secret;

    @Autowired
    public OnurimCatalogClient(@Value("${shop.identity.base-url:}") String baseUrl,
                               @Value("${shop.identity.secret:}") String secret) {
        this(buildClient(baseUrl), secret);
    }

    OnurimCatalogClient(RestClient restClient, String secret) {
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
    public CatalogSnapshot fetchSnapshot() {
        if (secret == null || secret.isBlank()) {
            log.error("shop.identity.secret is not configured");
            throw unavailable();
        }
        try {
            List<VendorBody> vendors = restClient.get()
                .uri("/internal/shop/catalog/vendors")
                .header(SECRET_HEADER, secret)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<List<VendorBody>>() {});
            if (vendors == null) {
                throw unavailable();
            }
            return new CatalogSnapshot(
                vendors.stream().map(OnurimCatalogClient::toVendor).toList(),
                fetchAllProducts());
        } catch (ShopBusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("온우림 카탈로그 호출 실패: {}", e.getMessage());
            throw unavailable();
        }
    }

    private static CatalogSnapshot.Vendor toVendor(VendorBody v) {
        List<CatalogSnapshot.Region> regions = v.regions() == null ? List.of() : v.regions().stream()
            .filter(java.util.Objects::nonNull)
            .map(r -> new CatalogSnapshot.Region(r.sido(), r.sigungu()))
            .toList();
        return new CatalogSnapshot.Vendor(v.companyId(), v.companyName(), v.available(), regions);
    }

    private List<CatalogSnapshot.Product> fetchAllProducts() {
        List<CatalogSnapshot.Product> products = new ArrayList<>();
        long afterId = 0;
        for (int page = 0; page < MAX_PAGES; page++) {
            final long cursor = afterId;
            ProductPageBody body = restClient.get()
                .uri(uri -> uri.path("/internal/shop/catalog/products")
                    .queryParam("afterId", cursor)
                    .queryParam("size", PAGE_SIZE)
                    .build())
                .header(SECRET_HEADER, secret)
                .retrieve()
                .body(ProductPageBody.class);
            if (body == null || body.items() == null) {
                throw unavailable();
            }
            body.items().forEach(i -> products.add(new CatalogSnapshot.Product(i.productId(), i.vendorCompanyId(),
                i.name(), i.price(), i.enabled(), i.deleted(), i.vendorAvailable(), i.category(),
                i.sortOrder(), i.memo())));
            if (body.nextAfterId() == null) {
                return products;
            }
            if (body.nextAfterId() <= afterId) {
                log.error("온우림 카탈로그 커서가 진행되지 않습니다: afterId={}, next={}", afterId, body.nextAfterId());
                throw unavailable();
            }
            afterId = body.nextAfterId();
        }
        log.error("온우림 카탈로그 페이지 수가 상한({})을 넘었습니다.", MAX_PAGES);
        throw unavailable();
    }

    private static ShopBusinessException unavailable() {
        return new ShopBusinessException(ShopErrorCode.SALE_SETTING_CATALOG_UNAVAILABLE);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record VendorBody(Long companyId, String companyName, boolean available, List<RegionBody> regions) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RegionBody(String sido, String sigungu) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProductPageBody(List<ProductBody> items, Long nextAfterId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProductBody(Long productId, Long vendorCompanyId, String name, long price, boolean enabled,
                       boolean deleted, boolean vendorAvailable, String category, int sortOrder, String memo) {}
}

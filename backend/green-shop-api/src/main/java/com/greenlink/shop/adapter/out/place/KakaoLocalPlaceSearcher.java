package com.greenlink.shop.adapter.out.place;

import com.greenlink.shopcore.application.place.dto.PlaceCandidate;
import com.greenlink.shopcore.application.place.port.PlaceSearcher;
import com.greenlink.shopcore.application.sitesetting.usecase.SiteSettingQuery;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * 카카오 로컬 키워드 검색. 키는 사이트 설정(KAKAO_REST_API_KEY, shop-admin 설정 > 사이트 설정)에서 읽는다.
 * 키가 없거나 장애·타임아웃이면 빈 목록(고객이 지역을 직접 고른다).
 * 같은 검색어는 24시간 메모리에 보관해 다시 부르지 않는다(단일 인스턴스 전제, 재시작하면 비워짐).
 */
@Component
class KakaoLocalPlaceSearcher implements PlaceSearcher {

    private static final Logger log = LoggerFactory.getLogger(KakaoLocalPlaceSearcher.class);
    private static final String ENDPOINT = "https://dapi.kakao.com/v2/local/search/keyword.json";
    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final long CACHE_TTL_MILLIS = Duration.ofHours(24).toMillis();
    private static final int CACHE_MAX_ENTRIES = 2000;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private record Entry(List<PlaceCandidate> places, long expiresAt) {}

    private final SiteSettingQuery siteSettings;
    private final HttpClient http;
    private final LongSupplier nowMillis;
    private final Map<String, Entry> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
            return size() > CACHE_MAX_ENTRIES;
        }
    };

    @Autowired
    KakaoLocalPlaceSearcher(SiteSettingQuery siteSettings) {
        this(siteSettings, newHttpClient(), System::currentTimeMillis);
    }

    KakaoLocalPlaceSearcher(SiteSettingQuery siteSettings, HttpClient http, LongSupplier nowMillis) {
        this.siteSettings = siteSettings;
        this.http = http;
        this.nowMillis = nowMillis;
    }

    @Override
    public List<PlaceCandidate> search(String query, int size) {
        String apiKey = siteSettings.value(SiteSettingKey.KAKAO_REST_API_KEY).orElse("");
        if (apiKey.isEmpty()) {
            return List.of();
        }
        String key = size + ":" + query;
        synchronized (cache) {
            Entry hit = cache.get(key);
            if (hit != null && hit.expiresAt() > nowMillis.getAsLong()) {
                return hit.places();
            }
        }
        try {
            HttpResponse<String> response = send(http, apiKey, query, size);
            if (response.statusCode() != 200) {
                log.warn("place.search.failed status={}", response.statusCode());
                return List.of();
            }
            List<PlaceCandidate> places = parse(response.body());
            synchronized (cache) {
                cache.put(key, new Entry(places, nowMillis.getAsLong() + CACHE_TTL_MILLIS));
            }
            return places;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (Exception e) {
            log.warn("place.search.failed reason={}", e.getClass().getSimpleName());
            return List.of();
        }
    }

    static HttpClient newHttpClient() {
        return HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    }

    static HttpResponse<String> send(HttpClient http, String apiKey, String query, int size)
        throws java.io.IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(ENDPOINT + "?size=" + size + "&query="
                + URLEncoder.encode(query, StandardCharsets.UTF_8)))
            .header("Authorization", "KakaoAK " + apiKey)
            .timeout(TIMEOUT)
            .GET()
            .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    static List<PlaceCandidate> parse(String body) {
        List<PlaceCandidate> out = new ArrayList<>();
        JsonNode documents = JSON.readTree(body).path("documents");
        for (JsonNode d : documents) {
            String address = d.path("address_name").asString("");
            String road = d.path("road_address_name").asString("");
            String[] tokens = (address.isBlank() ? road : address).trim().split("\\s+");
            String sido = tokens.length > 0 ? tokens[0] : "";
            // 세종은 시군구가 없어 둘째 토큰이 동·도로명이다. 추측하지 않고 비워 후보에서 빼면 고객이 지역을 고른다
            String sigungu = tokens.length > 1 && !sido.startsWith("세종") ? tokens[1] : "";
            out.add(new PlaceCandidate(d.path("place_name").asString(""), address.isBlank() ? road : address, road,
                sido, sigungu, d.path("category_name").asString("")));
        }
        return out;
    }
}

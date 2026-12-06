package com.greenlink.shop.adapter.out.kakao;

import com.greenlink.shopcore.application.customerauth.dto.KakaoUser;
import com.greenlink.shopcore.application.customerauth.port.KakaoOAuthClient;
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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** 카카오 로그인 REST(인가 코드 → 토큰 → 사용자 정보). 2xx 가 아니면 상태 코드만 담아 예외(응답 본문·토큰은 남기지 않는다). */
@Component
public class KakaoOAuthHttpClient implements KakaoOAuthClient {

    static final String AUTHORIZE_URL = "https://kauth.kakao.com/oauth/authorize";
    static final String TOKEN_URL = "https://kauth.kakao.com/oauth/token";
    static final String USER_URL = "https://kapi.kakao.com/v2/user/me";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient http;

    @Autowired
    public KakaoOAuthHttpClient() {
        this(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    }

    KakaoOAuthHttpClient(HttpClient http) {
        this.http = http;
    }

    @Override
    public String authorizeUrl(String clientId, String redirectUri, String state) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("client_id", clientId);
        params.put("redirect_uri", redirectUri);
        params.put("response_type", "code");
        params.put("state", state);
        return AUTHORIZE_URL + "?" + form(params);
    }

    @Override
    public String exchangeToken(String clientId, String clientSecret, String redirectUri, String code) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("grant_type", "authorization_code");
        params.put("client_id", clientId);
        params.put("redirect_uri", redirectUri);
        params.put("code", code);
        if (clientSecret != null && !clientSecret.isBlank()) {
            params.put("client_secret", clientSecret);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(TOKEN_URL))
            .header("Content-Type", "application/x-www-form-urlencoded;charset=utf-8")
            .timeout(READ_TIMEOUT)
            .POST(HttpRequest.BodyPublishers.ofString(form(params)))
            .build();
        String token = JSON.readTree(send(request, "token")).path("access_token").asString("");
        if (token.isBlank()) {
            throw new IllegalStateException("kakao token: empty access_token");
        }
        return token;
    }

    @Override
    public KakaoUser fetchUser(String accessToken) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(USER_URL))
            .header("Authorization", "Bearer " + accessToken)
            .timeout(READ_TIMEOUT)
            .GET()
            .build();
        return parseUser(send(request, "user"));
    }

    static KakaoUser parseUser(String body) {
        JsonNode root = JSON.readTree(body);
        JsonNode account = root.path("kakao_account");
        String id = root.path("id").isMissingNode() || root.path("id").isNull() ? null : root.path("id").asString();
        return new KakaoUser(id, text(account, "name"), text(account, "phone_number"), text(account, "gender"),
            text(account, "age_range"), text(account, "birthday"), text(account, "birthyear"));
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asString();
    }

    private String send(HttpRequest request, String step) {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("kakao " + step + ": HTTP " + response.statusCode());
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("kakao " + step + ": interrupted");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("kakao " + step + ": " + e.getClass().getSimpleName());
        }
    }

    private static String form(Map<String, String> params) {
        return params.entrySet().stream()
            .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
            .collect(Collectors.joining("&"));
    }
}

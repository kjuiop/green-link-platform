package com.greenlink.shop.adapter.out.link;

import okhttp3.Dns;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.BufferedSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.Proxy;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 사용자가 붙여넣은 부고·청첩 링크의 HTML 을 가져온다. 서버가 남의 주소로 요청을 보내는 기능이라 SSRF 를 막는다:
 * https·443 만, 사용자정보·IP 직접 입력 금지, 공인 IP 로만 연결(PublicOnlyDns), 리다이렉트마다 재검증, 시간·크기 상한.
 * URL 전체는 개인 정보가 담긴 링크라 로그에 남기지 않고 host 만 남긴다.
 */
@Component
class LinkFetcher {

    private static final Logger log = LoggerFactory.getLogger(LinkFetcher.class);
    static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_REDIRECTS = 3;
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9.]+$|:");
    private static final String USER_AGENT = "Mozilla/5.0 (compatible; AIFlowerLinkReader/1.0)";

    record Fetched(byte[] body, String charset, HttpUrl url) {}

    private final OkHttpClient client;

    @Autowired
    LinkFetcher() {
        this(Dns.SYSTEM);
    }

    LinkFetcher(Dns resolver) {
        this(resolver, null);
    }

    /** 테스트 전용: 실제 접속 대신 interceptor 가 응답을 만든다. 리다이렉트·크기·형식 검증 로직은 그대로 탄다. */
    LinkFetcher(Dns resolver, Interceptor fakeServer) {
        OkHttpClient.Builder builder = new OkHttpClient.Builder()
            .dns(new PublicOnlyDns(resolver))
            .proxy(Proxy.NO_PROXY)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .connectTimeout(Duration.ofSeconds(3))
            .readTimeout(Duration.ofSeconds(5))
            .callTimeout(Duration.ofSeconds(6));
        if (fakeServer != null) {
            builder.addInterceptor(fakeServer);
        }
        this.client = builder.build();
    }

    Optional<Fetched> fetch(String rawUrl) {
        HttpUrl url = HttpUrl.parse(rawUrl);
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!isAllowed(url)) {
                log.info("link.fetch rejected host={}", url == null ? "-" : url.host());
                return Optional.empty();
            }
            Request request = new Request.Builder().url(url).get()
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "ko-KR,ko;q=0.9")
                .build();
            try (Response response = client.newCall(request).execute()) {
                if (response.isRedirect()) {
                    String location = response.header("Location");
                    url = location == null ? null : url.resolve(location);
                    continue;
                }
                if (!response.isSuccessful()) {
                    log.info("link.fetch failed host={} status={}", url.host(), response.code());
                    return Optional.empty();
                }
                return read(response.body(), url);
            } catch (IOException | RuntimeException e) {
                log.info("link.fetch failed host={} cause={}", url.host(), e.getClass().getSimpleName());
                return Optional.empty();
            }
        }
        log.info("link.fetch too many redirects host={}", url == null ? "-" : url.host());
        return Optional.empty();
    }

    static boolean isAllowed(HttpUrl url) {
        return url != null
            && url.isHttps()
            && url.port() == 443
            && url.username().isEmpty()
            && url.password().isEmpty()
            && !IP_LITERAL.matcher(url.host()).find();
    }

    private static Optional<Fetched> read(ResponseBody body, HttpUrl url) throws IOException {
        if (body == null) {
            return Optional.empty();
        }
        MediaType type = body.contentType();
        if (type != null && !type.subtype().toLowerCase().contains("html")) {
            log.info("link.fetch not html host={} type={}", url.host(), type.type() + "/" + type.subtype());
            return Optional.empty();
        }
        BufferedSource source = body.source();
        source.request(MAX_BYTES);
        long size = Math.min(source.getBuffer().size(), MAX_BYTES);
        byte[] bytes = source.getBuffer().readByteArray(size);
        String charset = type == null || type.charset() == null ? null : type.charset().name();
        return Optional.of(new Fetched(bytes, charset, url));
    }
}

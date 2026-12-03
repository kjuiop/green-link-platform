package com.greenlink.shop.adapter.out.link;

import okhttp3.Dns;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 실제 접속 없이 interceptor 로 응답을 흉내 내 리다이렉트·크기·형식 방어를 확인한다. */
class LinkFetcherTest {

    private static final MediaType HTML = MediaType.get("text/html; charset=utf-8");

    private final List<String> requested = new ArrayList<>();

    private LinkFetcher fetcherWith(Map<String, Response.Builder> routes) {
        Interceptor fake = chain -> {
            String url = chain.request().url().toString();
            requested.add(url);
            Response.Builder builder = routes.get(url);
            if (builder == null) {
                builder = new Response.Builder().code(404).message("NF").body(ResponseBody.create("", HTML));
            }
            return builder.request(chain.request()).protocol(Protocol.HTTP_1_1).build();
        };
        return new LinkFetcher(Dns.SYSTEM, fake);
    }

    private static Response.Builder redirect(String location) {
        return new Response.Builder().code(302).message("Found").header("Location", location)
            .body(ResponseBody.create("", HTML));
    }

    private static Response.Builder ok(String body, MediaType type) {
        return new Response.Builder().code(200).message("OK").body(ResponseBody.create(body, type));
    }

    @Test
    void 허용된_리다이렉트는_따라간다() {
        LinkFetcher fetcher = fetcherWith(Map.of(
            "https://a.example.com/x", redirect("https://b.example.com/y"),
            "https://b.example.com/y", ok("<html>안녕</html>", HTML)));

        var fetched = fetcher.fetch("https://a.example.com/x");

        assertThat(fetched).isPresent();
        assertThat(fetched.get().url().host()).isEqualTo("b.example.com");
    }

    @Test
    void 내부_주소나_http로_가는_리다이렉트는_요청하지_않는다() {
        for (String target : List.of("http://b.example.com/", "https://127.0.0.1/", "https://169.254.169.254/latest",
            "https://[::1]/", "https://b.example.com:8080/", "https://user:pw@b.example.com/")) {
            requested.clear();
            LinkFetcher fetcher = fetcherWith(Map.of("https://a.example.com/x", redirect(target)));

            assertThat(fetcher.fetch("https://a.example.com/x")).as(target).isEmpty();
            assertThat(requested).as(target).containsExactly("https://a.example.com/x");
        }
    }

    @Test
    void 리다이렉트는_3번까지만_따라간다() {
        LinkFetcher fetcher = fetcherWith(Map.of(
            "https://a.example.com/0", redirect("https://a.example.com/1"),
            "https://a.example.com/1", redirect("https://a.example.com/2"),
            "https://a.example.com/2", redirect("https://a.example.com/3"),
            "https://a.example.com/3", redirect("https://a.example.com/4"),
            "https://a.example.com/4", ok("<html></html>", HTML)));

        assertThat(fetcher.fetch("https://a.example.com/0")).isEmpty();
        assertThat(requested).hasSize(4);
    }

    @Test
    void HTML이_아닌_응답은_버린다() {
        LinkFetcher fetcher = fetcherWith(Map.of(
            "https://a.example.com/x", ok("{\"a\":1}", MediaType.get("application/json"))));

        assertThat(fetcher.fetch("https://a.example.com/x")).isEmpty();
    }

    @Test
    void 본문은_1MB까지만_읽는다() {
        String big = "가".repeat(LinkFetcher.MAX_BYTES); // UTF-8 로 3MB
        LinkFetcher fetcher = fetcherWith(Map.of("https://a.example.com/x", ok(big, HTML)));

        var fetched = fetcher.fetch("https://a.example.com/x");

        assertThat(fetched).isPresent();
        assertThat(fetched.get().body()).hasSize(LinkFetcher.MAX_BYTES);
    }

    @Test
    void 오류_응답은_empty() {
        LinkFetcher fetcher = fetcherWith(Map.of());

        assertThat(fetcher.fetch("https://a.example.com/x")).isEmpty();
    }
}

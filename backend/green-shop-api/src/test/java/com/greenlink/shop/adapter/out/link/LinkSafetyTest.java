package com.greenlink.shop.adapter.out.link;

import okhttp3.HttpUrl;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LinkSafetyTest {

    private static InetAddress ip(String literal) throws UnknownHostException {
        return InetAddress.getByName(literal);
    }

    @Test
    void 내부망_루프백_메타데이터_주소는_공인_주소가_아니다() throws Exception {
        for (String blocked : List.of("127.0.0.1", "10.1.2.3", "172.16.0.1", "172.31.255.255", "192.168.0.10",
            "169.254.169.254", "100.64.0.1", "0.0.0.0", "198.18.0.1", "224.0.0.1", "255.255.255.255",
            "::1", "::", "fe80::1", "fc00::1", "fd12:3456::1", "::ffff:127.0.0.1", "::ffff:169.254.169.254",
            "64:ff9b::a9fe:a9fe")) {
            assertThat(PublicAddressPolicy.isPublic(ip(blocked))).as(blocked).isFalse();
        }
    }

    @Test
    void 공인_주소는_허용한다() throws Exception {
        for (String allowed : List.of("8.8.8.8", "172.32.0.1", "211.234.10.20", "2001:4860:4860::8888", "::ffff:8.8.8.8")) {
            assertThat(PublicAddressPolicy.isPublic(ip(allowed))).as(allowed).isTrue();
        }
    }

    @Test
    void DNS_결과에_내부_주소가_하나라도_섞이면_접속하지_않는다() throws Exception {
        PublicOnlyDns mixed = new PublicOnlyDns(host -> List.of(ip("8.8.8.8"), ip("10.0.0.5")));
        PublicOnlyDns internal = new PublicOnlyDns(host -> List.of(ip("169.254.169.254")));
        PublicOnlyDns ok = new PublicOnlyDns(host -> List.of(ip("8.8.8.8")));

        assertThatThrownBy(() -> mixed.lookup("evil.example.com")).isInstanceOf(UnknownHostException.class);
        assertThatThrownBy(() -> internal.lookup("metadata.example.com")).isInstanceOf(UnknownHostException.class);
        assertThat(ok.lookup("bugo.example.com")).hasSize(1);
    }

    @Test
    void https_443_도메인_링크만_허용한다() {
        assertThat(LinkFetcher.isAllowed(HttpUrl.parse("https://bugo.example.com/b?code=x=="))).isTrue();

        assertThat(LinkFetcher.isAllowed(HttpUrl.parse("http://bugo.example.com/"))).isFalse();
        assertThat(LinkFetcher.isAllowed(HttpUrl.parse("https://bugo.example.com:8443/"))).isFalse();
        assertThat(LinkFetcher.isAllowed(HttpUrl.parse("https://user:pw@bugo.example.com/"))).isFalse();
        assertThat(LinkFetcher.isAllowed(HttpUrl.parse("https://127.0.0.1/"))).isFalse();
        assertThat(LinkFetcher.isAllowed(HttpUrl.parse("https://2130706433/"))).isFalse();
        assertThat(LinkFetcher.isAllowed(HttpUrl.parse("https://[::1]/"))).isFalse();
        assertThat(LinkFetcher.isAllowed(null)).isFalse();
    }

    @Test
    void 내부_주소로_가는_링크는_요청하지_않고_empty() {
        LinkFetcher fetcher = new LinkFetcher(host -> List.of(InetAddress.getLoopbackAddress()));

        assertThat(fetcher.fetch("https://bugo.example.com/b")).isEmpty();
        assertThat(fetcher.fetch("http://bugo.example.com/b")).isEmpty();
        assertThat(fetcher.fetch("not a url")).isEmpty();
    }
}

package com.greenlink.shop.adapter.out.link;

import com.greenlink.shopcore.application.ai.dto.EventPage;
import com.greenlink.shopcore.application.ai.dto.EventReading;
import okhttp3.HttpUrl;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class LinkEventPageReaderTest {

    private static final String HTML = "<html><head><title>가상 부고</title></head><body><p>가상장례식장</p></body></html>";

    private static LinkFetcher fetcherReturning(String url) {
        LinkFetcher fetcher = mock(LinkFetcher.class);
        given(fetcher.fetch(url)).willReturn(Optional.of(
            new LinkFetcher.Fetched(HTML.getBytes(StandardCharsets.UTF_8), "UTF-8", HttpUrl.get(url))));
        return fetcher;
    }

    private static EventPageParser parser(String domain, EventReading result, RuntimeException failure) {
        return new EventPageParser() {
            public String name() { return domain; }
            public boolean supports(String host) { return EventPageParser.isDomain(host, domain); }
            public EventReading parse(Document doc) {
                if (failure != null) throw failure;
                return result;
            }
        };
    }

    @Test
    void 지원하는_사이트면_파서_결과와_페이지_글을_함께_돌려준다() {
        String url = "https://www.bugo.example.com/b";
        EventReading parsed = new EventReading("FUNERAL", "가상장례식장", "", "", "", "", List.of(), java.util.Map.of());
        LinkEventPageReader reader = new LinkEventPageReader(fetcherReturning(url),
            List.of(parser("other.example.com", null, null), parser("bugo.example.com", parsed, null)));

        EventPage page = reader.read(url).orElseThrow();

        assertThat(page.parsed()).isEqualTo(parsed);
        assertThat(page.text()).contains("가상 부고", "가상장례식장");
    }

    @Test
    void 지원하지_않는_사이트면_파서_결과_없이_페이지_글만_돌려준다() {
        String url = "https://unknown.example.com/b";
        LinkEventPageReader reader = new LinkEventPageReader(fetcherReturning(url), List.of(parser("bugo.example.com", null, null)));

        EventPage page = reader.read(url).orElseThrow();

        assertThat(page.parsed()).isNull();
        assertThat(page.text()).contains("가상장례식장");
    }

    @Test
    void 파서가_깨져도_예외_없이_페이지_글은_돌려준다() {
        String url = "https://bugo.example.com/b";
        LinkEventPageReader reader = new LinkEventPageReader(fetcherReturning(url),
            List.of(parser("bugo.example.com", null, new IllegalStateException("structure changed"))));

        EventPage page = reader.read(url).orElseThrow();

        assertThat(page.parsed()).isNull();
        assertThat(page.text()).contains("가상장례식장");
    }

    @Test
    void 가져오지_못하면_empty() {
        LinkFetcher fetcher = mock(LinkFetcher.class);
        given(fetcher.fetch("https://bugo.example.com/b")).willReturn(Optional.empty());

        assertThat(new LinkEventPageReader(fetcher, List.of()).read("https://bugo.example.com/b")).isEmpty();
    }
}

package com.greenlink.shop.adapter.out.link;

import com.greenlink.shopcore.application.ai.dto.EventPage;
import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.port.EventPageReader;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** 링크를 가져와(LinkFetcher) 사이트 전용 파서와 페이지 글 추출을 함께 돌린다. 파서가 깨져도 페이지 글은 돌려줘 AI 가 읽게 한다. */
@Component
class LinkEventPageReader implements EventPageReader {

    private static final Logger log = LoggerFactory.getLogger(LinkEventPageReader.class);

    private final LinkFetcher fetcher;
    private final List<EventPageParser> parsers;

    LinkEventPageReader(LinkFetcher fetcher, List<EventPageParser> parsers) {
        this.fetcher = fetcher;
        this.parsers = parsers;
    }

    @Override
    public Optional<EventPage> read(String url) {
        return fetcher.fetch(url).flatMap(this::toPage);
    }

    private Optional<EventPage> toPage(LinkFetcher.Fetched fetched) {
        String host = fetched.url().host();
        Document doc;
        try {
            doc = Jsoup.parse(new ByteArrayInputStream(fetched.body()), fetched.charset(), fetched.url().toString());
        } catch (IOException | RuntimeException e) {
            log.info("link.parse failed host={} cause={}", host, e.getClass().getSimpleName());
            return Optional.empty();
        }
        String text = PageTextExtractor.extract(doc);
        EventReading parsed = parsers.stream()
            .filter(p -> p.supports(host))
            .findFirst()
            .map(p -> parseSafely(p, doc, host))
            .orElse(null);
        log.info("link.read host={} parser={} parsed={} textLength={}", host,
            parsers.stream().filter(p -> p.supports(host)).map(EventPageParser::name).findFirst().orElse("-"),
            parsed != null, text.length());
        return Optional.of(new EventPage(text, parsed));
    }

    private static EventReading parseSafely(EventPageParser parser, Document doc, String host) {
        try {
            return parser.parse(doc);
        } catch (RuntimeException e) {
            // 사이트 구조가 바뀌었다는 신호. 기능은 AI 경로로 이어진다.
            log.warn("link.parser failed parser={} host={} cause={}", parser.name(), host, e.getClass().getSimpleName());
            return null;
        }
    }
}

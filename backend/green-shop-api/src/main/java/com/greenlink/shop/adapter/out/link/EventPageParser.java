package com.greenlink.shop.adapter.out.link;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import org.jsoup.nodes.Document;

import java.util.Locale;

/**
 * 부고·청첩 서비스 한 곳의 페이지 구조를 아는 파서. 새 서비스 지원 = 구현 클래스 1개 + 가짜 HTML 테스트 1개.
 * 구조가 바뀌어 값을 못 찾으면 빈 값을 돌려준다(예외를 던져도 호출부가 잡아 AI 로 넘긴다).
 * 근거(evidence)는 페이지 글에 그대로 있는 문구만 넣는다. 서버가 페이지 글과 대조해 없으면 버린다.
 */
interface EventPageParser {

    /** 로그에 남길 짧은 이름. */
    String name();

    boolean supports(String host);

    EventReading parse(Document doc);

    static boolean isDomain(String host, String domain) {
        String h = host.toLowerCase(Locale.ROOT);
        return h.equals(domain) || h.endsWith("." + domain);
    }

    static String clean(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }
}

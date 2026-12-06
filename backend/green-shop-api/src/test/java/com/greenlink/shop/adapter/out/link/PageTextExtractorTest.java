package com.greenlink.shop.adapter.out.link;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PageTextExtractorTest {

    @Test
    void 제목_설명_본문과_script_데이터의_한글_날짜_값을_모은다() {
        String html = """
            <html><head><title>테스트 결혼식에 초대합니다</title>
            <meta property="og:description" content="가나 ♥ 다라 결혼합니다">
            <style>.a{color:red}</style></head>
            <body><p>본문 안내</p>
            <script>window.__DATA__ = {"venue":"가상웨딩홀","date":"2026-12-05","time":"13:00","token":"abcdef123","name":"\\uac00\\ub098"};</script>
            <script src="/app.js"></script></body></html>""";

        String text = PageTextExtractor.extract(Jsoup.parse(html));

        assertThat(text).contains("테스트 결혼식에 초대합니다", "가나 ♥ 다라 결혼합니다", "본문 안내", "가상웨딩홀", "2026-12-05", "13:00", "가나");
        assertThat(text).doesNotContain("abcdef123", "color:red", "window.__DATA__");
    }

    @Test
    void 계좌번호_전화번호는_지우고_날짜_시각_주소_번지는_남긴다() {
        String masked = PageTextExtractor.maskNumbers(
            "신랑 110-468-071605 신한은행 / 문의 031-375-5236 / 010.1234.5678 / 3333236681889 "
                + "/ 2026-12-05 13:00 / 2026.12.05 / 경기 가상시 가상로 125 / 202호");

        assertThat(masked).doesNotContain("110-468-071605", "031-375-5236", "010.1234.5678", "3333236681889");
        assertThat(masked).contains("[번호] 신한은행", "2026-12-05 13:00", "2026.12.05", "가상로 125", "202호");
    }

    @Test
    void 추출한_페이지_글에도_적용된다() {
        String html = "<html><body><p>마음 전하실 곳 농협 302-1234-5678-91 홍길동</p></body></html>";

        assertThat(PageTextExtractor.extract(Jsoup.parse(html))).contains("마음 전하실 곳 농협 [번호] 홍길동");
    }

    @Test
    void 전체_길이는_상한을_넘지_않는다() {
        String html = "<html><body>" + "<p>가나다라마바사 아자차카</p>".repeat(2000) + "</body></html>";

        assertThat(PageTextExtractor.extract(Jsoup.parse(html))).hasSizeLessThanOrEqualTo(PageTextExtractor.MAX_LENGTH);
    }
}

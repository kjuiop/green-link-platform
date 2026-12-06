package com.greenlink.shop.adapter.out.link;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 실제 서비스 페이지의 구조만 흉내 낸 가짜 HTML. 실제 링크·실명은 넣지 않는다(개인 정보). */
class EventPageParsersTest {

    private static final String EBARO = """
        <html><body>
        <textarea id="shareTextarea" style="display:none">
        장례식장:가상장례식장
        장례식장주소:경기 가상시 가상로 1
        문의전화:031-000-0000
        </textarea>
        <div class="info-block">
          <p class="fit-line name-line"><span><span class="visible_go">故 </span> 홍길동 </span></p>
          <p class="fit-line info-line">( 남, 90세 )</p>
        </div>
        <dl><dt><strong>상 주</strong></dt><dd> 홍상주 </dd><dt><strong>딸</strong></dt><dd>홍딸</dd></dl>
        <ul>
          <li class="info_grid"><strong>빈 소</strong><span class="fw-bold">202호(특실)</span></li>
          <li class="info_grid"><strong>입 실</strong><span>2026년 12월 02일 13시 25분</span></li>
          <li class="info_grid"><strong>입 관</strong><span>2026년 12월 03일 09시 00분</span></li>
          <li class="info_grid"><strong>발 인</strong><span>2026년 12월 04일 11시 00분</span></li>
          <li class="info_grid"><strong>장 지</strong><span>가상공원</span></li>
        </ul>
        </body></html>""";

    private static final String SALON = """
        <html><body>
        <span var="groomFirstName">길동</span><span var="brideFirstName">순이</span>
        <div var="weddingDateText">2026년 12월 5일 토요일 오후 3시</div>
        <span var="placeName">가상 웨딩홀</span><span var="hallName">그랜드홀</span>
        <span var="placeAddr1">경기 가상시 웨딩로 2</span>
        <span var="groomLastName">홍</span><span var="brideLastName">김</span>
        <span var="groomBankHolder">홍길동</span>
        </body></html>""";

    private static final String BOJAGI = """
        <html><head><title>길동♡순이의 결혼식에 초대합니다.</title></head><body><div id="root"></div>
        <script>window.__V5__ = {"invite":{"couple":{"groom":{"name":"길동"},"bride":{"name":"순이"}},
        "sectionTitles":{"location":"오시는 길"},
        "location":{"venue":"가상호텔","hall":"2층 볼룸","address":"경기 가상시 호텔로 3","mapRoad":"경기 가상시 호텔길 4"},
        "dayOf":{"date":"2026-12-05","time":"13:00"}}}; (function(){ if (window.x) { boot(); } })();</script>
        <script type="module" src="/v5/main.js"></script>
        </body></html>""";

    @Test
    void e_baro_부고에서_식장_빈소_주소_고인_상주_입관_발인을_읽는다() {
        EbaroBugoParser parser = new EbaroBugoParser();
        assertThat(parser.supports("e-baro.co.kr")).isTrue();
        assertThat(parser.supports("www.e-baro.co.kr")).isTrue();
        assertThat(parser.supports("e-baro.co.kr.evil.com")).isFalse();

        EventReading r = parser.parse(Jsoup.parse(EBARO));

        assertThat(r.kind()).isEqualTo("FUNERAL");
        assertThat(r.venueName()).isEqualTo("가상장례식장 202호(특실)");
        assertThat(r.address()).isEqualTo("경기 가상시 가상로 1");
        assertThat(r.targetName()).isEqualTo("故 홍길동");
        assertThat(r.hostName()).isEqualTo("홍상주");
        assertThat(r.scheduledAt()).isEmpty();
        assertThat(r.scheduleCandidates()).containsExactly(
            new EventReading.Candidate("입관", "2026-12-03T09:00", "2026년 12월 03일 09시 00분"),
            new EventReading.Candidate("발인", "2026-12-04T11:00", "2026년 12월 04일 11시 00분"));
        assertThat(r.evidence()).containsEntry("venueName", "가상장례식장").containsEntry("targetName", "故 홍길동");
    }

    @Test
    void salondeletter_청첩에서_식장_주소_일시_신랑신부를_읽는다() {
        SalondeletterParser parser = new SalondeletterParser();
        assertThat(parser.supports("salondeletter.com")).isTrue();

        EventReading r = parser.parse(Jsoup.parse(SALON));

        assertThat(r.kind()).isEqualTo("WEDDING");
        assertThat(r.venueName()).isEqualTo("가상 웨딩홀 그랜드홀");
        assertThat(r.address()).isEqualTo("경기 가상시 웨딩로 2");
        assertThat(r.scheduledAt()).isEqualTo("2026-12-05T15:00");
        assertThat(r.targetName()).isEqualTo("홍길동 ♥ 김순이");
        assertThat(r.evidence()).containsEntry("scheduledAt", "2026년 12월 5일 토요일 오후 3시");
    }

    @Test
    void bojagicard_청첩은_script_JSON에서_읽고_섹션_제목_location은_무시한다() {
        BojagicardParser parser = new BojagicardParser();
        assertThat(parser.supports("bojagicard.com")).isTrue();

        EventReading r = parser.parse(Jsoup.parse(BOJAGI));

        assertThat(r.venueName()).isEqualTo("가상호텔 2층 볼룸");
        assertThat(r.address()).isEqualTo("경기 가상시 호텔로 3");
        assertThat(r.scheduledAt()).isEqualTo("2026-12-05T13:00");
        assertThat(r.targetName()).isEqualTo("길동 ♥ 순이");
    }

    @Test
    void 구조가_바뀐_페이지는_예외_없이_빈_값을_돌려준다() {
        String changed = "<html><body><p>새 디자인</p><script>window.__V5__ = {broken</script></body></html>";

        EventReading ebaro = new EbaroBugoParser().parse(Jsoup.parse(changed));
        EventReading salon = new SalondeletterParser().parse(Jsoup.parse(changed));
        EventReading bojagi = new BojagicardParser().parse(Jsoup.parse(changed));

        for (EventReading r : new EventReading[] {ebaro, salon, bojagi}) {
            assertThat(r.venueName()).isEmpty();
            assertThat(r.scheduledAt()).isEmpty();
            assertThat(r.scheduleCandidates()).isEmpty();
        }
    }
}

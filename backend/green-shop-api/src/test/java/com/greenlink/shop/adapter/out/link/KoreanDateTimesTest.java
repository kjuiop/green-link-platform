package com.greenlink.shop.adapter.out.link;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KoreanDateTimesTest {

    @Test
    void 청첩장_부고장에_쓰는_날짜_시각을_읽는다() {
        assertThat(KoreanDateTimes.parse("2026년 12월 5일 토요일 오후 3시")).isEqualTo("2026-12-05T15:00");
        assertThat(KoreanDateTimes.parse("2026년 12월 03일 09시 00분")).isEqualTo("2026-12-03T09:00");
        assertThat(KoreanDateTimes.parse("2026년 12월 5일 오전 11시 30분")).isEqualTo("2026-12-05T11:30");
        assertThat(KoreanDateTimes.parse("2026년 12월 5일 낮 12시 반")).isEqualTo("2026-12-05T12:30");
        assertThat(KoreanDateTimes.parse("2026.12.05 (토) 13:30")).isEqualTo("2026-12-05T13:30");
        assertThat(KoreanDateTimes.parse("2026-12-05 오후 1:00")).isEqualTo("2026-12-05T13:00");
        assertThat(KoreanDateTimes.parse("2026년 12월 5일 오전 12시")).isEqualTo("2026-12-05T00:00");
        assertThat(KoreanDateTimes.combine("2026-12-05", "13:00")).isEqualTo("2026-12-05T13:00");
    }

    @Test
    void 날짜_뒤에_먼저_나오는_시각을_쓴다() {
        assertThat(KoreanDateTimes.parse("2026년 12월 5일 오후 3시 (문의 10:30~18:00)")).isEqualTo("2026-12-05T15:00");
        assertThat(KoreanDateTimes.parse("2026.12.05 13:30 (입장 오후 1시)")).isEqualTo("2026-12-05T13:30");
    }

    @Test
    void 연도나_시각이_없거나_틀린_값은_빈_문자열() {
        assertThat(KoreanDateTimes.parse("12월 5일 오후 3시")).isEmpty();
        assertThat(KoreanDateTimes.parse("2026년 12월 5일")).isEmpty();
        assertThat(KoreanDateTimes.parse("2026년 13월 40일 오후 3시")).isEmpty();
        assertThat(KoreanDateTimes.parse(null)).isEmpty();
        assertThat(KoreanDateTimes.combine("", "")).isEmpty();
    }
}

package com.greenlink.shopcore.application.ai.support;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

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

    @Test
    void 연도가_없는_문구는_오늘_기준_가까운_앞날로_연도를_채운다() {
        LocalDate today = LocalDate.of(2026, 12, 4);
        assertThat(KoreanDateTimes.parse("12월 7일 오전 7시", today)).isEqualTo("2026-12-07T07:00");
        assertThat(KoreanDateTimes.parse("12월 3일 (목) 오후 2시", today)).isEqualTo("2026-12-03T14:00");
        assertThat(KoreanDateTimes.parse("1월 9일 토요일 낮 12시 반", today)).isEqualTo("2027-01-09T12:30");
        assertThat(KoreanDateTimes.parse("2026년 12월 5일 오후 3시", today)).isEqualTo("2026-12-05T15:00");
    }

    @Test
    void 연도_채우기도_시각이_없거나_틀린_날짜는_빈_문자열() {
        LocalDate today = LocalDate.of(2026, 12, 4);
        assertThat(KoreanDateTimes.parse("12월 7일", today)).isEmpty();
        assertThat(KoreanDateTimes.parse("2월 30일 오후 1시", today)).isEmpty();
        assertThat(KoreanDateTimes.parse("2026년 12월 5일", today)).isEmpty();
        assertThat(KoreanDateTimes.parse(null, today)).isEmpty();
    }
}

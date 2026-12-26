package com.greenlink.shopcore.application.ai.service;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;
import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.application.ai.dto.ReadSource;
import com.greenlink.shopcore.application.ai.dto.ReadStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** normalize 의 일정 정리 규칙. 가상 데이터만 사용한다(실제 부고 문구·이름 금지). */
class AiReadServiceNormalizeTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 9, 0);
    private static final String TEXT = "[부고] 故 홍길동님 별세. 빈소: 가상병원 장례식장 3호 / 입관: 12월 29일 오후 7시 / 발인: 12월 30일 오전 8시";

    private final AiReadService service = new AiReadService(null, null, null, null, null, null, null, null);

    private static EventReading reading(String scheduledAt, List<EventReading.Candidate> candidates) {
        return new EventReading("FUNERAL", "가상병원 장례식장", "", scheduledAt, "홍길동", "",
            candidates, Map.of("venueName", "가상병원 장례식장 3호"));
    }

    @Test
    void 후보가_하나뿐이면_읽은_일정으로_올리고_근거도_옮긴다() {
        EventReadResult r = service.normalize(
            reading("", List.of(new EventReading.Candidate("발인", "2026-12-30T08:00", "발인: 12월 30일 오전 8시"))),
            TEXT, NOW, ReadSource.TEXT);

        assertThat(r.scheduledAt()).isEqualTo("2026-12-30T08:00");
        assertThat(r.scheduleCandidates()).isEmpty();
        assertThat(r.evidence()).containsEntry("scheduledAt", "발인: 12월 30일 오전 8시");
        assertThat(r.missingFields()).doesNotContain("scheduledAt");
        assertThat(r.status()).isEqualTo(ReadStatus.READ);
    }

    @Test
    void 원문에_없는_후보_근거는_옮기지_않는다() {
        EventReadResult r = service.normalize(
            reading("", List.of(new EventReading.Candidate("발인", "2026-12-30T08:00", "발인: 1월 1일"))),
            TEXT, NOW, ReadSource.TEXT);

        assertThat(r.scheduledAt()).isEqualTo("2026-12-30T08:00");
        assertThat(r.evidence()).doesNotContainKey("scheduledAt");
    }

    @Test
    void 후보가_둘_이상이면_고객이_고르게_그대로_둔다() {
        EventReadResult r = service.normalize(
            reading("", List.of(
                new EventReading.Candidate("입관", "2026-12-29T19:00", "입관: 12월 29일 오후 7시"),
                new EventReading.Candidate("발인", "2026-12-30T08:00", "발인: 12월 30일 오전 8시"))),
            TEXT, NOW, ReadSource.TEXT);

        assertThat(r.scheduledAt()).isEmpty();
        assertThat(r.scheduleCandidates()).hasSize(2);
        assertThat(r.missingFields()).contains("scheduledAt");
        assertThat(r.status()).isEqualTo(ReadStatus.PARTIAL);
    }

    @Test
    void 읽을_수_없는_후보_하나는_올리지_않는다() {
        EventReadResult r = service.normalize(
            reading("", List.of(new EventReading.Candidate("발인", "2020-01-01T08:00", "발인: 12월 30일 오전 8시"))),
            TEXT, NOW, ReadSource.TEXT);

        assertThat(r.scheduledAt()).isEmpty();
        assertThat(r.scheduleCandidates()).isEmpty();
    }

    @Test
    void 일정을_이미_읽었으면_후보는_건드리지_않는다() {
        EventReadResult r = service.normalize(
            reading("2026-12-30T08:00", List.of(new EventReading.Candidate("입관", "2026-12-29T19:00", "입관: 12월 29일 오후 7시"))),
            TEXT, NOW, ReadSource.TEXT);

        assertThat(r.scheduledAt()).isEqualTo("2026-12-30T08:00");
        assertThat(r.scheduleCandidates()).hasSize(1);
    }
}

package com.greenlink.shop.adapter.out.ai;

import com.greenlink.shopcore.application.ai.dto.EventReading;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ToolOutputMapperTest {

    @Test
    void 정상_입력을_EventReading_으로_옮긴다() {
        EventReading r = ToolOutputMapper.map(Map.of(
            "kind", "funeral",
            "venueName", "서울아산병원 장례식장",
            "scheduledAt", "2026-12-05T09:00",
            "scheduleCandidates", List.of(Map.of("label", "발인", "value", "2026-12-05T09:00", "evidence", "발인 오전 9시")),
            "evidence", Map.of("venueName", "서울아산병원", "ignored", "x")));

        assertThat(r.kind()).isEqualTo("funeral");
        assertThat(r.venueName()).isEqualTo("서울아산병원 장례식장");
        assertThat(r.address()).isNull();
        assertThat(r.scheduleCandidates()).containsExactly(new EventReading.Candidate("발인", "2026-12-05T09:00", "발인 오전 9시"));
        assertThat(r.evidence()).containsOnlyKeys("venueName");
    }

    @Test
    void 타입이_틀린_값은_버린다() {
        EventReading r = ToolOutputMapper.map(Map.of(
            "kind", 5,
            "venueName", List.of("a"),
            "scheduleCandidates", "not-a-list",
            "evidence", "not-a-map"));

        assertThat(r.kind()).isNull();
        assertThat(r.venueName()).isNull();
        assertThat(r.scheduleCandidates()).isEmpty();
        assertThat(r.evidence()).isEmpty();
    }

    @Test
    void 후보는_최대_10개까지만_읽고_맵이_아닌_항목은_건너뛴다() {
        List<Object> items = new ArrayList<>();
        items.add("string-item");
        for (int i = 0; i < 20; i++) {
            items.add(Map.of("label", "l" + i, "value", "v" + i));
        }

        EventReading r = ToolOutputMapper.map(Map.of("scheduleCandidates", items));

        assertThat(r.scheduleCandidates()).hasSize(9);
    }

    @Test
    void null_입력은_AI_UNAVAILABLE() {
        assertThatThrownBy(() -> ToolOutputMapper.map(null)).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ShopErrorCode.AI_UNAVAILABLE));
    }

    @Test
    void 이미지_읽기는_transcript를_함께_옮기고_없거나_문자열이_아니면_빈_글() {
        var withText = ToolOutputMapper.mapImage(Map.of("venueName", "가상 장례식장", "transcript", "빈소 가상 장례식장"));
        assertThat(withText.reading().venueName()).isEqualTo("가상 장례식장");
        assertThat(withText.transcript()).isEqualTo("빈소 가상 장례식장");

        assertThat(ToolOutputMapper.mapImage(Map.of("transcript", 42)).transcript()).isEmpty();
        assertThat(ToolOutputMapper.mapImage(Map.of()).transcript()).isEmpty();
    }
}

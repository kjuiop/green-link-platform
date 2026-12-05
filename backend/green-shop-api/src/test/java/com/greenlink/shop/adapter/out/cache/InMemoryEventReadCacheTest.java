package com.greenlink.shop.adapter.out.cache;

import com.greenlink.shopcore.application.ai.dto.EventKind;
import com.greenlink.shopcore.application.ai.dto.EventReadResult;
import com.greenlink.shopcore.application.ai.dto.ReadSource;
import com.greenlink.shopcore.application.ai.dto.ReadStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryEventReadCacheTest {

    private final AtomicLong now = new AtomicLong(1_000L);

    private static EventReadResult result(String venue) {
        return new EventReadResult(ReadStatus.PARTIAL, EventKind.FUNERAL, venue, "", "", "", "", List.of(), Map.of(),
            List.of("address", "scheduledAt", "targetName"), ReadSource.PARSER, null);
    }

    @Test
    void 저장한_결과를_유효_시간_동안_돌려준다() {
        InMemoryEventReadCache cache = new InMemoryEventReadCache(100L, 10, now::get);
        cache.put("k", result("가상병원 장례식장"));

        now.addAndGet(99L);
        assertThat(cache.get("k")).map(EventReadResult::venueName).contains("가상병원 장례식장");
        assertThat(cache.get("없는키")).isEmpty();
    }

    @Test
    void 유효_시간이_지나면_돌려주지_않는다() {
        InMemoryEventReadCache cache = new InMemoryEventReadCache(100L, 10, now::get);
        cache.put("k", result("가상병원 장례식장"));

        now.addAndGet(100L);
        assertThat(cache.get("k")).isEmpty();
    }

    @Test
    void 최대_건수를_넘으면_가장_오래_안_쓴_것부터_버린다() {
        InMemoryEventReadCache cache = new InMemoryEventReadCache(100L, 2, now::get);
        cache.put("a", result("A"));
        cache.put("b", result("B"));
        cache.get("a");
        cache.put("c", result("C"));

        assertThat(cache.get("a")).isPresent();
        assertThat(cache.get("b")).isEmpty();
        assertThat(cache.get("c")).isPresent();
    }
}

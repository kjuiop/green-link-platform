package com.greenlink.shop.adapter.out.ratelimit;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryAiUsageLimiterTest {

    private static final String A = "session:aaaaaaaa-0000-0000-0000-000000000000";
    private static final String B = "session:bbbbbbbb-0000-0000-0000-000000000000";

    private final AtomicLong now = new AtomicLong(1_000_000L);
    private final InMemoryAiUsageLimiter limiter = new InMemoryAiUsageLimiter(100, now::get);

    @Test
    void 사용자별로_시간당_100회까지_허용한다() {
        for (int i = 0; i < 100; i++) {
            assertThat(limiter.tryConsume(A)).isTrue();
        }
        assertThat(limiter.tryConsume(A)).isFalse();
        assertThat(limiter.tryConsume(B)).isTrue();
    }

    @Test
    void 한_시간이_지나면_다시_허용한다() {
        for (int i = 0; i < 100; i++) {
            limiter.tryConsume(A);
        }
        now.addAndGet(3_600_001L);

        assertThat(limiter.tryConsume(A)).isTrue();
    }

    @Test
    void 초기화하면_바로_다시_허용하고_다른_사용자는_그대로다() {
        for (int i = 0; i < 100; i++) {
            limiter.tryConsume(A);
            limiter.tryConsume(B);
        }

        limiter.reset(A);

        assertThat(limiter.tryConsume(A)).isTrue();
        assertThat(limiter.tryConsume(B)).isFalse();
    }

    @Test
    void 사용자_키가_없으면_항상_허용하고_초기화도_무시한다() {
        for (int i = 0; i < 200; i++) {
            assertThat(limiter.tryConsume(null)).isTrue();
        }
        limiter.reset(null);
    }

    @Test
    void 오래된_기록은_청소된다() {
        limiter.tryConsume(A);
        now.addAndGet(3_600_001L);

        limiter.evictStale();

        for (int i = 0; i < 100; i++) {
            assertThat(limiter.tryConsume(A)).isTrue();
        }
    }
}

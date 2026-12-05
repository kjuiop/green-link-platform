package com.greenlink.shop.adapter.out.ratelimit;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter.Bucket;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class InMemorySignupRateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000_000L);
    private final InMemorySignupRateLimiter limiter = new InMemorySignupRateLimiter(now::get);

    @Test
    void 가입은_IP당_1시간에_5회까지_허용하고_6번째는_거부한다() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1")).isTrue();
        }
        assertThat(limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1")).isFalse();
    }

    @Test
    void IP가_다르면_독립적으로_센다() {
        for (int i = 0; i < 5; i++) {
            limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1");
        }
        assertThat(limiter.tryAcquire(Bucket.SIGNUP, "2.2.2.2")).isTrue();
    }

    @Test
    void 윈도가_지나면_다시_허용한다() {
        for (int i = 0; i < 5; i++) {
            limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1");
        }
        now.addAndGet(3_600_001L);

        assertThat(limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1")).isTrue();
    }

    @Test
    void 조회_버킷은_가입_버킷과_별도로_더_넉넉한_한도를_가진다() {
        for (int i = 0; i < 5; i++) {
            limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1");
        }
        for (int i = 0; i < 30; i++) {
            assertThat(limiter.tryAcquire(Bucket.LOOKUP, "1.1.1.1")).isTrue();
        }
        assertThat(limiter.tryAcquire(Bucket.LOOKUP, "1.1.1.1")).isFalse();
    }

    @Test
    void AI_읽기는_공유_IP를_고려해_IP당_300회까지_허용한다() {
        for (int i = 0; i < 300; i++) {
            assertThat(limiter.tryAcquire(Bucket.AI_READ, "1.1.1.1")).isTrue();
        }
        assertThat(limiter.tryAcquire(Bucket.AI_READ, "1.1.1.1")).isFalse();
        assertThat(limiter.tryAcquire(Bucket.AI_READ, "2.2.2.2")).isTrue();
    }

    @Test
    void 오래된_기록은_청소된다() {
        limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1");
        now.addAndGet(3_600_001L);

        limiter.evictStale();

        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1")).isTrue();
        }
    }

    @Test
    void 비밀번호_설정_버킷은_IP당_1시간에_10회까지_허용하고_다른_버킷과_독립이다() {
        for (int i = 0; i < 10; i++) {
            assertThat(limiter.tryAcquire(Bucket.PASSWORD_SETUP, "1.1.1.1")).isTrue();
        }
        assertThat(limiter.tryAcquire(Bucket.PASSWORD_SETUP, "1.1.1.1")).isFalse();
        assertThat(limiter.tryAcquire(Bucket.SIGNUP, "1.1.1.1")).isTrue();
    }

    @Test
    void 주문_접수는_IP당_1시간에_10회까지_허용하고_주문_조회_버킷과_독립이다() {
        for (int i = 0; i < 10; i++) {
            assertThat(limiter.tryAcquire(Bucket.ORDER_CREATE, "1.1.1.1")).isTrue();
        }
        assertThat(limiter.tryAcquire(Bucket.ORDER_CREATE, "1.1.1.1")).isFalse();
        assertThat(limiter.tryAcquire(Bucket.ORDER_LOOKUP, "1.1.1.1")).isTrue();
    }

    @Test
    void 주문_조회는_IP당_1시간에_30회까지_허용한다() {
        for (int i = 0; i < 30; i++) {
            assertThat(limiter.tryAcquire(Bucket.ORDER_LOOKUP, "1.1.1.1")).isTrue();
        }
        assertThat(limiter.tryAcquire(Bucket.ORDER_LOOKUP, "1.1.1.1")).isFalse();
    }

    @Test
    void 모든_버킷에_한도가_있다() {
        for (Bucket bucket : Bucket.values()) {
            assertThat(limiter.tryAcquire(bucket, "9.9.9.9")).as(bucket.name()).isTrue();
        }
    }

    @Test
    void 회원_로그인은_IP당_30회까지_허용한다() {
        for (int i = 0; i < 30; i++) {
            assertThat(limiter.tryAcquire(Bucket.CUSTOMER_LOGIN, "1.1.1.1")).isTrue();
        }
        assertThat(limiter.tryAcquire(Bucket.CUSTOMER_LOGIN, "1.1.1.1")).isFalse();
    }
}

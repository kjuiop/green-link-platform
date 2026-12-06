package com.greenlink.shop.adapter.out.ratelimit;

import com.greenlink.shopcore.application.ai.port.AiUsageLimiter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** 단일 인스턴스용 사용자별 1시간 슬라이딩 윈도. 다중 인스턴스가 되면 공유 저장소 기반 구현으로 교체해야 한다. */
@Component
public class InMemoryAiUsageLimiter implements AiUsageLimiter {

    private static final long WINDOW_MILLIS = Duration.ofHours(1).toMillis();

    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final int limitPerHour;
    private final LongSupplier nowMillis;

    @Autowired
    public InMemoryAiUsageLimiter(@Value("${shop.ai.user-limit-per-hour:100}") int limitPerHour) {
        this(limitPerHour, System::currentTimeMillis);
    }

    InMemoryAiUsageLimiter(int limitPerHour, LongSupplier nowMillis) {
        this.limitPerHour = limitPerHour;
        this.nowMillis = nowMillis;
    }

    @Override
    public boolean tryConsume(String userKey) {
        if (userKey == null) {
            return true;
        }
        long now = nowMillis.getAsLong();
        Deque<Long> deque = hits.computeIfAbsent(userKey, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= now - WINDOW_MILLIS) {
                deque.pollFirst();
            }
            if (deque.size() >= limitPerHour) {
                return false;
            }
            deque.addLast(now);
            return true;
        }
    }

    @Override
    public void reset(String userKey) {
        if (userKey != null) {
            hits.remove(userKey);
        }
    }

    @Scheduled(fixedDelay = 600_000)
    void evictStale() {
        long cutoff = nowMillis.getAsLong() - WINDOW_MILLIS;
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast() <= cutoff;
            }
        });
    }
}

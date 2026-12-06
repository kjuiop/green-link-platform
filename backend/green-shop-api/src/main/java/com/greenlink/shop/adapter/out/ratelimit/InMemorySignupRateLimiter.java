package com.greenlink.shop.adapter.out.ratelimit;

import com.greenlink.shopcore.application.auth.port.SignupRateLimiter;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** 단일 인스턴스용 슬라이딩 윈도 제한기. 다중 인스턴스가 되면 공유 저장소 기반 구현으로 교체해야 한다. */
@Component
public class InMemorySignupRateLimiter implements SignupRateLimiter {

    private static final Duration WINDOW = Duration.ofHours(1);
    private static final Map<Bucket, Integer> LIMITS = new EnumMap<>(Map.ofEntries(
        Map.entry(Bucket.SIGNUP, 5), Map.entry(Bucket.LOOKUP, 30), Map.entry(Bucket.PASSWORD_SETUP, 10),
        Map.entry(Bucket.ORDER_CREATE, 10), Map.entry(Bucket.ORDER_LOOKUP, 30),
        // 공유 IP(통신사·장례식장 와이파이)를 고려해 넉넉히. 사람 단위 한도는 InMemoryAiUsageLimiter(AI 호출만).
        Map.entry(Bucket.AI_READ, 300),
        Map.entry(Bucket.AI_INTERPRET, 600),
        // 대화 기록 저장(wreath 메시지 묶음). 한 주문 대화가 수십 번 보내도 넉넉하게.
        Map.entry(Bucket.CONVERSATION_LOG, 1200),
        // 장소 검색(카카오 로컬). 한 주문에 몇 번이면 충분
        Map.entry(Bucket.PLACE_SEARCH, 300),
        // 휴대폰 인증 문자(비용 발생). 번호별 한도(1분 간격·하루 10회)는 서비스에서 따로 본다
        Map.entry(Bucket.PHONE_VERIFY_SEND, 20),
        Map.entry(Bucket.PHONE_VERIFY_CONFIRM, 60),
        // wreath 회원 가입·로그인(카카오 포함)·비밀번호 재설정
        Map.entry(Bucket.CUSTOMER_SIGNUP, 10),
        Map.entry(Bucket.CUSTOMER_LOGIN, 30),
        Map.entry(Bucket.CUSTOMER_PASSWORD_RESET, 10),
        // 결제 승인: 정상은 주문당 1~2번, 실패 재시도 여유
        Map.entry(Bucket.PAYMENT_CONFIRM, 20)));

    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final LongSupplier nowMillis;

    public InMemorySignupRateLimiter() {
        this(System::currentTimeMillis);
    }

    InMemorySignupRateLimiter(LongSupplier nowMillis) {
        this.nowMillis = nowMillis;
    }

    @Override
    public boolean tryAcquire(Bucket bucket, String clientKey) {
        long now = nowMillis.getAsLong();
        long cutoff = now - WINDOW.toMillis();
        Deque<Long> deque = hits.computeIfAbsent(bucket + ":" + clientKey, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= LIMITS.get(bucket)) {
                return false;
            }
            deque.addLast(now);
            return true;
        }
    }

    @Scheduled(fixedDelay = 600_000)
    void evictStale() {
        long cutoff = nowMillis.getAsLong() - WINDOW.toMillis();
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast() <= cutoff;
            }
        });
    }
}

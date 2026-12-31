package com.greenlink.shopcore.application.customer.importing;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 미리보기에서 정리한 고객 목록을 확정할 때까지 메모리에 둔다(#1220). 1시간 지나면 버린다.
 * 파일을 한 번만 올리고, 저장은 작은 묶음으로 나눠 보내기 위해서다(샵어드민 API 는 Vercel 프록시의 요청 크기·시간 제한을 받는다).
 * shop-api 를 다시 띄우면 사라진다 — 그때는 파일을 다시 올리면 된다(이미 저장된 고객은 합치기라 두 번 들어가지 않는다).
 */
@Component
public class CustomerImportStore {

    static final Duration TTL = Duration.ofHours(1);
    static final int MAX_SESSIONS = 20;

    public record Session(String token, Long brandId, Long adminId, Instant createdAt, List<ImportCustomer> customers) {}

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Clock clock;

    public CustomerImportStore(Clock clock) {
        this.clock = clock;
    }

    public Session put(Long brandId, Long adminId, List<ImportCustomer> customers) {
        evict();
        Session s = new Session(UUID.randomUUID().toString(), brandId, adminId, clock.instant(), List.copyOf(customers));
        sessions.put(s.token(), s);
        return s;
    }

    /** 같은 관리자·브랜드의 만료 전 세션만 */
    public Optional<Session> get(String token, Long brandId, Long adminId) {
        evict();
        Session s = token == null ? null : sessions.get(token);
        if (s == null || !s.brandId().equals(brandId) || !s.adminId().equals(adminId)) {
            return Optional.empty();
        }
        return Optional.of(s);
    }

    private void evict() {
        Instant cutoff = clock.instant().minus(TTL);
        sessions.values().removeIf(s -> s.createdAt().isBefore(cutoff));
        while (sessions.size() >= MAX_SESSIONS) {
            sessions.values().stream().min((a, b) -> a.createdAt().compareTo(b.createdAt()))
                .ifPresent(oldest -> sessions.remove(oldest.token()));
        }
    }
}

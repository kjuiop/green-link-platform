package com.greenlink.shop.adapter.out.cache;

import com.greenlink.shopcore.application.ai.dto.EventReadResult;
import com.greenlink.shopcore.application.ai.port.EventReadCache;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * 단일 인스턴스용 읽기 결과 보관(유효 시간 + 최대 건수 LRU). 재시작하면 비워진다(다시 읽을 뿐).
 * 다중 인스턴스가 되면 공유 저장소 기반 구현으로 교체해야 한다.
 */
@Component
public class InMemoryEventReadCache implements EventReadCache {

    private record Entry(EventReadResult result, long expiresAt) {}

    private final Map<String, Entry> entries;
    private final long ttlMillis;
    private final LongSupplier nowMillis;

    @Autowired
    public InMemoryEventReadCache(@Value("${shop.ai.read-cache.ttl-hours:12}") long ttlHours,
                                  @Value("${shop.ai.read-cache.max-entries:2000}") int maxEntries) {
        this(Duration.ofHours(ttlHours).toMillis(), maxEntries, System::currentTimeMillis);
    }

    InMemoryEventReadCache(long ttlMillis, int maxEntries, LongSupplier nowMillis) {
        this.ttlMillis = ttlMillis;
        this.nowMillis = nowMillis;
        this.entries = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
                return size() > maxEntries;
            }
        };
    }

    @Override
    public synchronized Optional<EventReadResult> get(String key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expiresAt() <= nowMillis.getAsLong()) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.result());
    }

    @Override
    public synchronized void put(String key, EventReadResult result) {
        entries.put(key, new Entry(result, nowMillis.getAsLong() + ttlMillis));
    }
}

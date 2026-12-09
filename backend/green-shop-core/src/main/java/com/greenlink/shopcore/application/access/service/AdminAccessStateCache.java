package com.greenlink.shopcore.application.access.service;

import com.greenlink.shopcore.application.access.dto.AdminAccessState;
import com.greenlink.shopcore.application.access.dto.ShopAdminChangedEvent;
import com.greenlink.shopcore.application.access.usecase.AdminAccessStateQuery;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.port.ShopBrandMemberRepository;
import com.greenlink.shopcore.domain.member.port.ShopAdminMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * 관리자 상태(승인·정지, 역할, 회사, 배정 브랜드) 캐시(#1066). 요청마다 DB 를 보지 않고,
 * 관리자·브랜드 배정이 바뀌면(커밋 직후) 비워서 다음 요청부터 바로 새 상태를 쓴다.
 * DB 를 직접 고친 경우를 위해 TTL 이 지나면 다시 읽는다.
 */
@Service
public class AdminAccessStateCache implements AdminAccessStateQuery {

    static final long TTL_MILLIS = 300_000;

    private record Entry(Optional<AdminAccessState> state, long loadedAt) {}

    private final ShopAdminMemberRepository memberRepository;
    private final ShopBrandMemberRepository brandMemberRepository;
    private final LongSupplier clock;
    private final Map<Long, Entry> entries = new ConcurrentHashMap<>();
    /** 비울 때마다 올린다 — 비우기 전에 읽기 시작한 값이 비운 뒤에 다시 들어가지 않게 */
    private final java.util.concurrent.atomic.AtomicLong generation = new java.util.concurrent.atomic.AtomicLong();

    @Autowired
    public AdminAccessStateCache(ShopAdminMemberRepository memberRepository, ShopBrandMemberRepository brandMemberRepository) {
        this(memberRepository, brandMemberRepository, System::currentTimeMillis);
    }

    AdminAccessStateCache(ShopAdminMemberRepository memberRepository, ShopBrandMemberRepository brandMemberRepository,
                          LongSupplier clock) {
        this.memberRepository = memberRepository;
        this.brandMemberRepository = brandMemberRepository;
        this.clock = clock;
    }

    @Override
    public Optional<AdminAccessState> current(Long adminId) {
        if (adminId == null) {
            return Optional.empty();
        }
        long now = clock.getAsLong();
        Entry entry = entries.get(adminId);
        if (entry == null || now - entry.loadedAt() > TTL_MILLIS) {
            long gen = generation.get();
            entry = new Entry(load(adminId), now);
            if (generation.get() == gen) {
                entries.put(adminId, entry);
            }
        }
        return entry.state();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAdminChanged(ShopAdminChangedEvent event) {
        generation.incrementAndGet();
        entries.clear();
    }

    private Optional<AdminAccessState> load(Long adminId) {
        return memberRepository.findByAdminId(adminId).map(m -> {
            Set<Long> brandIds = m.getRole() == ShopRole.BRAND_ADMIN
                ? brandMemberRepository.findBrandIdsByMemberId(m.getId()) : Set.of();
            return new AdminAccessState(m.getId(), m.getRole(), m.getCompanyId(), m.getStatus(), brandIds);
        });
    }
}

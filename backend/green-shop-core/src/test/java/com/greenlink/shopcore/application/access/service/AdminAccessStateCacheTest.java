package com.greenlink.shopcore.application.access.service;

import com.greenlink.shopcore.application.access.dto.AdminAccessState;
import com.greenlink.shopcore.application.access.dto.ShopAdminChangedEvent;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.brand.port.ShopBrandMemberRepository;
import com.greenlink.shopcore.domain.member.model.ShopAdminMember;
import com.greenlink.shopcore.domain.member.model.ShopAdminStatus;
import com.greenlink.shopcore.domain.member.port.ShopAdminMemberRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class AdminAccessStateCacheTest {

    private final ShopAdminMemberRepository members = mock(ShopAdminMemberRepository.class);
    private final ShopBrandMemberRepository brandMembers = mock(ShopBrandMemberRepository.class);
    private final AtomicLong now = new AtomicLong(1_000);
    private final AdminAccessStateCache cache = new AdminAccessStateCache(members, brandMembers, now::get);

    private static ShopAdminMember member(ShopRole role, ShopAdminStatus status) {
        return ShopAdminMember.of(5L, 10L, 7L, role, role, status, LocalDateTime.of(2026, 12, 9, 10, 0), null, null, null);
    }

    @Test
    void 처음_한_번만_읽고_이후는_캐시() {
        given(members.findByAdminId(10L)).willReturn(Optional.of(member(ShopRole.PARTNER_ADMIN, ShopAdminStatus.APPROVED)));
        cache.current(10L);
        cache.current(10L);
        assertThat(cache.current(10L)).get().extracting(AdminAccessState::role).isEqualTo(ShopRole.PARTNER_ADMIN);
        verify(members, times(1)).findByAdminId(10L);
        verify(brandMembers, never()).findBrandIdsByMemberId(anyLong());
    }

    @Test
    void 브랜드관리자는_배정_브랜드까지_담는다() {
        given(members.findByAdminId(10L)).willReturn(Optional.of(member(ShopRole.BRAND_ADMIN, ShopAdminStatus.APPROVED)));
        given(brandMembers.findBrandIdsByMemberId(5L)).willReturn(Set.of(100L, 101L));
        assertThat(cache.current(10L)).get().extracting(AdminAccessState::brandIds).isEqualTo(Set.of(100L, 101L));
    }

    @Test
    void 관리자가_바뀌면_비우고_다음_요청에_새_상태() {
        given(members.findByAdminId(10L)).willReturn(
            Optional.of(member(ShopRole.PARTNER_ADMIN, ShopAdminStatus.APPROVED)),
            Optional.of(member(ShopRole.PARTNER_ADMIN, ShopAdminStatus.SUSPENDED)));
        assertThat(cache.current(10L)).get().matches(AdminAccessState::active);
        cache.onAdminChanged(new ShopAdminChangedEvent());
        assertThat(cache.current(10L)).get().matches(s -> !s.active());
    }

    @Test
    void TTL이_지나면_다시_읽는다() {
        given(members.findByAdminId(10L)).willReturn(Optional.of(member(ShopRole.PARTNER_ADMIN, ShopAdminStatus.APPROVED)));
        cache.current(10L);
        now.addAndGet(AdminAccessStateCache.TTL_MILLIS + 1);
        cache.current(10L);
        verify(members, times(2)).findByAdminId(10L);
    }

    @Test
    void 관리자_행이_없으면_empty_이고_null_id는_조회하지_않는다() {
        given(members.findByAdminId(10L)).willReturn(Optional.empty());
        assertThat(cache.current(10L)).isEmpty();
        assertThat(cache.current(null)).isEmpty();
    }

    @Test
    void 읽는_도중_관리자가_바뀌면_그_값은_캐시에_넣지_않는다() {
        given(members.findByAdminId(10L)).willAnswer(inv -> {
            cache.onAdminChanged(new ShopAdminChangedEvent()); // 읽는 사이 다른 요청이 정지 처리·커밋
            return Optional.of(member(ShopRole.PARTNER_ADMIN, ShopAdminStatus.APPROVED));
        }).willReturn(Optional.of(member(ShopRole.PARTNER_ADMIN, ShopAdminStatus.SUSPENDED)));
        cache.current(10L);
        assertThat(cache.current(10L)).get().matches(s -> !s.active());
    }
}

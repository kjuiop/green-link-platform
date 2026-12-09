package com.greenlink.shop.security;

import com.greenlink.shopcore.application.menu.dto.ShopMenusChangedEvent;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class MenuApiAccessCacheTest {

    private final ShopMenuRepository repo = mock(ShopMenuRepository.class);
    private final AtomicLong now = new AtomicLong(1_000);
    private final MenuApiAccessCache cache = new MenuApiAccessCache(repo, now::get);
    private final ShopMenu a = ShopMenu.of(1L, null, "a", "/a", null, 1, Set.of(ShopRole.PARTNER_ADMIN), List.of("/api/a"));
    private final ShopMenu b = ShopMenu.of(2L, null, "b", "/b", null, 1, Set.of(ShopRole.PARTNER_ADMIN), List.of("/api/b"));

    @Test
    void 처음_한_번_읽고_TTL_안에는_다시_읽지_않는다() {
        given(repo.findAll()).willReturn(List.of(a));
        cache.menus();
        now.addAndGet(MenuApiAccessCache.TTL_MILLIS);
        assertThat(cache.menus()).containsExactly(a);
        verify(repo, times(1)).findAll();
    }

    @Test
    void 메뉴가_바뀌면_바로_다시_읽는다() {
        given(repo.findAll()).willReturn(List.of(a), List.of(b));
        cache.menus();
        cache.onMenusChanged(new ShopMenusChangedEvent());
        assertThat(cache.menus()).containsExactly(b);
    }

    @Test
    void TTL이_지나면_다시_읽는다() {
        given(repo.findAll()).willReturn(List.of(a), List.of(b));
        cache.menus();
        now.addAndGet(MenuApiAccessCache.TTL_MILLIS + 1);
        assertThat(cache.menus()).containsExactly(b);
    }

    @Test
    void 갱신이_실패하면_이전_값을_쓰고_처음부터_실패하면_예외() {
        given(repo.findAll()).willReturn(List.of(a)).willThrow(new IllegalStateException("db"));
        cache.menus();
        now.addAndGet(MenuApiAccessCache.TTL_MILLIS + 1);
        assertThat(cache.menus()).containsExactly(a);

        ShopMenuRepository broken = mock(ShopMenuRepository.class);
        given(broken.findAll()).willThrow(new IllegalStateException("db"));
        assertThatThrownBy(() -> new MenuApiAccessCache(broken, now::get).menus()).isInstanceOf(IllegalStateException.class);
    }
}

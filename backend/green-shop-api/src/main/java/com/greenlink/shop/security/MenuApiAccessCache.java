package com.greenlink.shop.security;

import com.greenlink.shopcore.application.menu.dto.ShopMenusChangedEvent;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.function.LongSupplier;

/**
 * API 권한 판단에 쓰는 메뉴 스냅샷(#1064). 메뉴가 바뀌면 커밋 직후 다시 읽고,
 * 안전장치로 일정 시간이 지나면 요청 시점에 다시 읽는다(컨테이너가 늘어나도 수렴).
 */
@Component
public class MenuApiAccessCache {

    static final long TTL_MILLIS = 60_000;
    private static final Logger log = LoggerFactory.getLogger(MenuApiAccessCache.class);

    private final ShopMenuRepository menuRepository;
    private final LongSupplier clock;
    private volatile List<ShopMenu> menus;
    private volatile long loadedAt;

    @Autowired
    public MenuApiAccessCache(ShopMenuRepository menuRepository) {
        this(menuRepository, System::currentTimeMillis);
    }

    MenuApiAccessCache(ShopMenuRepository menuRepository, LongSupplier clock) {
        this.menuRepository = menuRepository;
        this.clock = clock;
    }

    public List<ShopMenu> menus() {
        List<ShopMenu> current = menus;
        if (current == null || clock.getAsLong() - loadedAt > TTL_MILLIS) {
            return reload();
        }
        return current;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMenusChanged(ShopMenusChangedEvent event) {
        reload();
    }

    synchronized List<ShopMenu> reload() {
        try {
            List<ShopMenu> loaded = List.copyOf(menuRepository.findAll());
            menus = loaded;
            loadedAt = clock.getAsLong();
            return loaded;
        } catch (RuntimeException e) {
            // DB 오류 시 이전 스냅샷 유지. 처음부터 없으면 예외를 올려 요청을 막는다(권한을 넓히지 않음)
            if (menus == null) {
                throw e;
            }
            log.warn("메뉴 권한 캐시 갱신 실패 — 이전 값을 사용합니다", e);
            return menus;
        }
    }
}

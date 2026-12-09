package com.greenlink.shopcore.domain.menu;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.MenuApiAccess;
import com.greenlink.shopcore.domain.menu.model.MenuApiAccess.Decision;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MenuApiAccessTest {

    private static ShopMenu menu(long id, Set<ShopRole> roles, String... patterns) {
        return ShopMenu.of(id, null, "m" + id, "/m" + id, null, 1, roles, List.of(patterns));
    }

    private final ShopMenu customers = menu(1, Set.of(ShopRole.PARTNER_ADMIN), "/api/brands/*/customers/**");
    private final ShopMenu dashboard = menu(2, Set.of(ShopRole.BRAND_ADMIN, ShopRole.PARTNER_ADMIN), "GET /api/brands/*/dashboard",
        "GET /api/brands/*/customers/**");

    @Test
    void 역할이_메뉴를_가지면_허용() {
        assertThat(MenuApiAccess.decide(List.of(customers), ShopRole.PARTNER_ADMIN, "PUT", "/api/brands/1/customers/3/memo"))
            .isEqualTo(Decision.ALLOW);
    }

    @Test
    void 맞는_메뉴가_있지만_역할이_없으면_거절() {
        assertThat(MenuApiAccess.decide(List.of(customers), ShopRole.BRAND_ADMIN, "PUT", "/api/brands/1/customers/3/memo"))
            .isEqualTo(Decision.DENY);
    }

    @Test
    void 여러_메뉴에_걸린_API는_하나라도_권한이_있으면_허용() {
        assertThat(MenuApiAccess.decide(List.of(customers, dashboard), ShopRole.BRAND_ADMIN, "GET", "/api/brands/1/customers/3"))
            .isEqualTo(Decision.ALLOW);
        assertThat(MenuApiAccess.decide(List.of(customers, dashboard), ShopRole.BRAND_ADMIN, "PUT", "/api/brands/1/customers/3/memo"))
            .isEqualTo(Decision.DENY);
    }

    @Test
    void 어느_메뉴에도_없으면_미연결() {
        assertThat(MenuApiAccess.decide(List.of(customers), ShopRole.PARTNER_ADMIN, "GET", "/api/members"))
            .isEqualTo(Decision.UNMAPPED);
    }

    @Test
    void 슈퍼관리자는_항상_허용() {
        assertThat(MenuApiAccess.decide(List.of(customers), ShopRole.SUPER_ADMIN, "PUT", "/api/brands/1/customers/3/memo"))
            .isEqualTo(Decision.ALLOW);
    }

    @Test
    void 역할이_없으면_맞는_메뉴가_있어도_거절() {
        assertThat(MenuApiAccess.decide(List.of(customers), null, "GET", "/api/brands/1/customers"))
            .isEqualTo(Decision.DENY);
    }
}

package com.greenlink.shopcore.domain.menu.model;

import com.greenlink.shopcore.domain.auth.ShopRole;

import java.util.Collection;

/**
 * 메뉴 권한으로 API 접근을 판단한다(#1064). 권한의 기준은 메뉴에 부여된 역할(DB)뿐이다.
 * 경로에 맞는 메뉴가 여럿이면 역할이 그중 하나라도 가지면 허용한다.
 */
public final class MenuApiAccess {

    public enum Decision { ALLOW, DENY, UNMAPPED }

    private MenuApiAccess() {}

    public static Decision decide(Collection<ShopMenu> menus, ShopRole role, String method, String uri) {
        if (role == ShopRole.SUPER_ADMIN) {
            return Decision.ALLOW;
        }
        boolean mapped = false;
        for (ShopMenu menu : menus) {
            if (menu.isGroup() || !menu.matchesApi(method, uri)) {
                continue;
            }
            if (role != null && menu.isVisibleTo(role)) {
                return Decision.ALLOW;
            }
            mapped = true;
        }
        return mapped ? Decision.DENY : Decision.UNMAPPED;
    }
}

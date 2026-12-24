package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.MenuNode;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;

import java.util.Comparator;
import java.util.List;

public record AdminMenuResponse(Long id, Long parentId, String name, String url, String icon, int sortOrder,
                                List<ShopRole> roles, List<String> apiPatterns, boolean group, boolean protectedMenu,
                                List<AdminMenuResponse> children) {

    public static AdminMenuResponse from(MenuNode node) {
        return of(node.menu(), node.children().stream().map(c -> of(c, List.of())).toList());
    }

    private static AdminMenuResponse of(ShopMenu m, List<AdminMenuResponse> children) {
        return new AdminMenuResponse(m.getId(), m.getParentId(), m.getName(), m.getUrl(), m.getIcon(), m.getSortOrder(),
            m.getRoles().stream().sorted(Comparator.naturalOrder()).toList(), m.getApiPatterns(), m.isGroup(), m.isProtected(), children);
    }
}

package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.domain.menu.model.MenuNode;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;

import java.util.List;

public record MenuResponse(Long id, String name, String url, String icon, List<MenuResponse> children) {

    public static MenuResponse from(MenuNode node) {
        ShopMenu m = node.menu();
        return new MenuResponse(m.getId(), m.getName(), m.getUrl(), m.getIcon(),
            node.children().stream().map(MenuResponse::leaf).toList());
    }

    private static MenuResponse leaf(ShopMenu m) {
        return new MenuResponse(m.getId(), m.getName(), m.getUrl(), m.getIcon(), List.of());
    }
}

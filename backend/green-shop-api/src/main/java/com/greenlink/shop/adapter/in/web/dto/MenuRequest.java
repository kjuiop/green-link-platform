package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.menu.dto.MenuCommand;
import com.greenlink.shopcore.domain.auth.ShopRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

public record MenuRequest(@NotBlank @Size(max = 100) String name, @Size(max = 200) String url,
                          @Size(max = 50) String icon, Long parentId, Integer sortOrder, Set<ShopRole> roles,
                          @Size(max = 20) List<@Size(max = 200) String> apiPatterns) {

    public MenuCommand toCommand() {
        return new MenuCommand(name, url, icon, parentId, sortOrder, roles, apiPatterns);
    }
}

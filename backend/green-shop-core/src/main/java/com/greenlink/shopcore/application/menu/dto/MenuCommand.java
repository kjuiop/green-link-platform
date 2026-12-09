package com.greenlink.shopcore.application.menu.dto;

import com.greenlink.shopcore.domain.auth.ShopRole;

import java.util.List;
import java.util.Set;

/** apiPatterns 가 null 이면 수정 시 기존 패턴 유지(#1064). */
public record MenuCommand(String name, String url, String icon, Long parentId, Integer sortOrder, Set<ShopRole> roles,
                          List<String> apiPatterns) {

    public MenuCommand(String name, String url, String icon, Long parentId, Integer sortOrder, Set<ShopRole> roles) {
        this(name, url, icon, parentId, sortOrder, roles, null);
    }
}

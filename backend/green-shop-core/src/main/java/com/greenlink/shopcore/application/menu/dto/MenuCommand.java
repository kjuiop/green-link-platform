package com.greenlink.shopcore.application.menu.dto;

import com.greenlink.shopcore.domain.auth.ShopRole;

import java.util.Set;

public record MenuCommand(String name, String url, String icon, Long parentId, Integer sortOrder, Set<ShopRole> roles) {}

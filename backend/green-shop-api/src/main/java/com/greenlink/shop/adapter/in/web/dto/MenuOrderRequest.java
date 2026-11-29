package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.menu.dto.MenuPlacement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record MenuOrderRequest(@NotEmpty @Valid List<Item> items) {

    public record Item(@NotNull Long id, Long parentId, int sortOrder) {}

    public List<MenuPlacement> toPlacements() {
        return items.stream().map(i -> new MenuPlacement(i.id(), i.parentId(), i.sortOrder())).toList();
    }
}

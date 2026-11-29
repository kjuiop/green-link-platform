package com.greenlink.shopcore.domain.menu.model;

import com.greenlink.shopcore.domain.auth.ShopRole;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record MenuNode(ShopMenu menu, List<ShopMenu> children) {

    private static final Comparator<ShopMenu> ORDER = Comparator
        .comparingInt(ShopMenu::getSortOrder)
        .thenComparing(ShopMenu::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    /**
     * 평면 목록을 2단계 트리로 만든다. role이 null이면 전체(관리용), 있으면 해당 역할에 보이는 것만 남기며
     * 보이는 하위 항목이 없는 그룹은 제외한다.
     */
    public static List<MenuNode> build(List<ShopMenu> all, ShopRole role) {
        Map<Long, List<ShopMenu>> childrenByParent = all.stream()
            .filter(m -> m.getParentId() != null)
            .collect(Collectors.groupingBy(ShopMenu::getParentId));

        return all.stream()
            .filter(m -> m.getParentId() == null)
            .filter(m -> m.isGroup() || role == null || m.isVisibleTo(role))
            .sorted(ORDER)
            .map(m -> new MenuNode(m, m.isGroup() ? visibleChildren(childrenByParent.get(m.getId()), role) : List.of()))
            .filter(n -> !n.menu().isGroup() || role == null || !n.children().isEmpty())
            .toList();
    }

    private static List<ShopMenu> visibleChildren(List<ShopMenu> children, ShopRole role) {
        if (children == null) {
            return List.of();
        }
        return children.stream()
            .filter(c -> role == null || c.isVisibleTo(role))
            .sorted(ORDER)
            .toList();
    }
}

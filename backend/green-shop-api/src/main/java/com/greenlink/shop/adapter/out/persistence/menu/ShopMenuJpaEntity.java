package com.greenlink.shop.adapter.out.persistence.menu;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "shop_menus")
public class ShopMenuJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "parent_id")
    private Long parentId;

    // 그룹은 빈 문자열로 저장한다: #800 DDL의 url NOT NULL이 update로 해제되지 않은 DB가 있다.
    @Column(length = 200)
    private String url;

    @Column(length = 50)
    private String icon;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_menu_roles", joinColumns = @JoinColumn(name = "menu_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private Set<ShopRole> roles = new HashSet<>();

    // 이 메뉴가 쓰는 API 경로 패턴(#1064). roles 와 함께 EAGER 이므로 Set 으로 둔다(bag 두 개 동시 fetch 불가)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_menu_api_patterns", joinColumns = @JoinColumn(name = "menu_id"))
    @Column(name = "pattern", nullable = false, length = 200)
    private Set<String> apiPatterns = new HashSet<>();

    protected ShopMenuJpaEntity() {}

    static ShopMenuJpaEntity from(ShopMenu m) {
        ShopMenuJpaEntity e = new ShopMenuJpaEntity();
        e.id = m.getId();
        e.parentId = m.getParentId();
        e.name = m.getName();
        e.url = m.getUrl() == null ? "" : m.getUrl();
        e.icon = m.getIcon();
        e.sortOrder = m.getSortOrder();
        e.roles = new HashSet<>(m.getRoles());
        e.apiPatterns = new HashSet<>(m.getApiPatterns());
        return e;
    }

    ShopMenu toDomain() {
        Set<ShopRole> copy = roles.isEmpty() ? EnumSet.noneOf(ShopRole.class) : EnumSet.copyOf(roles);
        String domainUrl = url == null || url.isBlank() ? null : url;
        return ShopMenu.of(id, parentId, name, domainUrl, icon, sortOrder, copy, apiPatterns);
    }
}

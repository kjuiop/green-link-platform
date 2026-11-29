package com.greenlink.shopcore.application.menu;

import com.greenlink.shopcore.application.menu.service.GetMenusService;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.MenuNode;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class GetMenusServiceTest {

    private static final Set<ShopRole> ALL = EnumSet.allOf(ShopRole.class);

    @Mock ShopMenuRepository menuRepository;

    private GetMenusService service;

    @BeforeEach
    void setUp() {
        service = new GetMenusService(menuRepository);
    }

    private ShopMenu item(Long id, Long parentId, String name, String url, int order, Set<ShopRole> roles) {
        return ShopMenu.of(id, parentId, name, url, null, order, roles);
    }

    private ShopMenu group(Long id, String name, int order) {
        return ShopMenu.of(id, null, name, null, null, order, Set.of());
    }

    @Test
    void 역할에_보이는_메뉴를_정렬_순서대로_반환한다() {
        given(menuRepository.findAll()).willReturn(List.of(
            item(2L, null, "주문 관리", "/orders", 2, ALL),
            item(1L, null, "대시보드", "/dashboard", 1, ALL),
            item(3L, null, "온우림 이용 신청", "/onurim", 3, Set.of(ShopRole.PARTNER_ADMIN))));

        assertThat(service.getMenus(ShopRole.PARTNER_ADMIN)).extracting(n -> n.menu().getName())
            .containsExactly("대시보드", "주문 관리", "온우림 이용 신청");
        assertThat(service.getMenus(ShopRole.BRAND_ADMIN)).extracting(n -> n.menu().getName())
            .containsExactly("대시보드", "주문 관리");
    }

    @Test
    void 그룹은_보이는_하위_항목만_담아_반환한다() {
        given(menuRepository.findAll()).willReturn(List.of(
            group(10L, "설정", 8),
            item(11L, 10L, "업체 계정 관리", "/settings/companies", 2, Set.of(ShopRole.SUPER_ADMIN)),
            item(12L, 10L, "메뉴 관리", "/settings/menus", 1, Set.of(ShopRole.SUPER_ADMIN)),
            item(13L, 10L, "내 정보", "/settings/me", 3, ALL)));

        List<MenuNode> superAdmin = service.getMenus(ShopRole.SUPER_ADMIN);
        List<MenuNode> partner = service.getMenus(ShopRole.PARTNER_ADMIN);

        assertThat(superAdmin).hasSize(1);
        assertThat(superAdmin.get(0).children()).extracting(ShopMenu::getName)
            .containsExactly("메뉴 관리", "업체 계정 관리", "내 정보");
        assertThat(partner.get(0).children()).extracting(ShopMenu::getName).containsExactly("내 정보");
    }

    @Test
    void 보이는_하위_항목이_없는_그룹은_숨긴다() {
        given(menuRepository.findAll()).willReturn(List.of(
            item(1L, null, "대시보드", "/dashboard", 1, ALL),
            group(10L, "설정", 8),
            item(11L, 10L, "메뉴 관리", "/settings/menus", 1, Set.of(ShopRole.SUPER_ADMIN))));

        assertThat(service.getMenus(ShopRole.BRAND_ADMIN)).extracting(n -> n.menu().getName())
            .containsExactly("대시보드");
    }

    @Test
    void 같은_url의_메뉴도_역할별로_각자_보인다() {
        given(menuRepository.findAll()).willReturn(List.of(
            item(1L, null, "관리자 관리", "/admins", 6, Set.of(ShopRole.PARTNER_ADMIN)),
            group(10L, "설정", 8),
            item(11L, 10L, "관리자 관리", "/admins", 3, Set.of(ShopRole.SUPER_ADMIN))));

        assertThat(service.getMenus(ShopRole.PARTNER_ADMIN)).extracting(n -> n.menu().getName())
            .containsExactly("관리자 관리");
        List<MenuNode> superAdmin = service.getMenus(ShopRole.SUPER_ADMIN);
        assertThat(superAdmin).extracting(n -> n.menu().getName()).containsExactly("설정");
        assertThat(superAdmin.get(0).children()).extracting(ShopMenu::getName).containsExactly("관리자 관리");
    }
}

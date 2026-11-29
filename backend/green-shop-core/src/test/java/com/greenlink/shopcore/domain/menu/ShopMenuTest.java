package com.greenlink.shopcore.domain.menu;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.global.exception.ErrorCode;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopMenuTest {

    private static final Set<ShopRole> SUPER = Set.of(ShopRole.SUPER_ADMIN);

    private void assertInvalid(Runnable call) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo((ErrorCode) ShopErrorCode.MENU_INVALID));
    }

    @Test
    void url이_있으면_항목으로_만들어지고_앞뒤_공백은_제거된다() {
        ShopMenu m = ShopMenu.create(5L, " 메뉴 ", " /a ", " icon ", 3, SUPER);

        assertThat(m.isGroup()).isFalse();
        assertThat(m.getName()).isEqualTo("메뉴");
        assertThat(m.getUrl()).isEqualTo("/a");
        assertThat(m.getIcon()).isEqualTo("icon");
        assertThat(m.getParentId()).isEqualTo(5L);
    }

    @Test
    void url이_비어_있으면_역할_없는_최상위_그룹이다() {
        ShopMenu g = ShopMenu.create(null, "설정", " ", null, 1, SUPER);

        assertThat(g.isGroup()).isTrue();
        assertThat(g.getRoles()).isEmpty();
        assertThat(g.getUrl()).isNull();
    }

    @Test
    void 그룹은_상위를_가질_수_없다() {
        assertInvalid(() -> ShopMenu.create(1L, "그룹", null, null, 1, Set.of()));
    }

    @Test
    void 이름_url_역할_규칙을_위반하면_거부된다() {
        assertInvalid(() -> ShopMenu.create(null, " ", "/a", null, 1, SUPER));
        assertInvalid(() -> ShopMenu.create(null, "x".repeat(101), "/a", null, 1, SUPER));
        assertInvalid(() -> ShopMenu.create(null, "메뉴", "a", null, 1, SUPER));
        assertInvalid(() -> ShopMenu.create(null, "메뉴", "/" + "a".repeat(200), null, 1, SUPER));
        assertInvalid(() -> ShopMenu.create(null, "메뉴", "/a", "i".repeat(51), 1, SUPER));
        assertInvalid(() -> ShopMenu.create(null, "메뉴", "/a", null, 1, Set.of()));
        assertInvalid(() -> ShopMenu.create(null, "메뉴", "/a", null, 1, null));
    }

    @Test
    void 내용을_바꿔도_id와_위치는_유지된다() {
        ShopMenu m = ShopMenu.of(3L, 9L, "a", "/a", null, 4, SUPER);

        ShopMenu next = m.withContent("b", "/b", "icon", Set.of(ShopRole.PARTNER_ADMIN));

        assertThat(next.getId()).isEqualTo(3L);
        assertThat(next.getParentId()).isEqualTo(9L);
        assertThat(next.getSortOrder()).isEqualTo(4);
        assertThat(next.getName()).isEqualTo("b");
        assertThat(next.isVisibleTo(ShopRole.PARTNER_ADMIN)).isTrue();
        assertThat(next.isVisibleTo(ShopRole.SUPER_ADMIN)).isFalse();
    }

    @Test
    void 그룹과_항목_사이로_종류를_바꿀_수_없다() {
        ShopMenu item = ShopMenu.of(1L, null, "a", "/a", null, 1, SUPER);
        ShopMenu group = ShopMenu.of(2L, null, "g", null, null, 1, Set.of());

        assertInvalid(() -> item.withContent("a", null, null, Set.of()));
        assertInvalid(() -> group.withContent("g", "/g", null, SUPER));
    }

    @Test
    void 보호_메뉴는_메뉴_관리_url로_식별한다() {
        assertThat(ShopMenu.of(1L, null, "m", "/settings/menus", null, 1, SUPER).isProtected()).isTrue();
        assertThat(ShopMenu.of(2L, null, "m", "/settings/companies", null, 1, SUPER).isProtected()).isFalse();
    }
}

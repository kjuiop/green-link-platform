package com.greenlink.shop.adapter.out.persistence.menu;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ShopMenuJpaEntityTest {

    private static Object field(ShopMenuJpaEntity entity, String name) throws Exception {
        Field f = ShopMenuJpaEntity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(entity);
    }

    @Test
    void 그룹은_NOT_NULL_컬럼에도_저장되도록_빈_문자열로_변환하고_다시_null로_복원한다() throws Exception {
        ShopMenu group = ShopMenu.create(null, "설정", null, "settings", 1, Set.of());

        ShopMenuJpaEntity entity = ShopMenuJpaEntity.from(group);

        assertThat(field(entity, "url")).isEqualTo("");
        ShopMenu restored = entity.toDomain();
        assertThat(restored.getUrl()).isNull();
        assertThat(restored.isGroup()).isTrue();
    }

    @Test
    void 일반_메뉴의_url은_그대로_유지한다() throws Exception {
        ShopMenu menu = ShopMenu.create("메뉴 관리", "/settings/menus", "menus", 1, EnumSet.of(ShopRole.SUPER_ADMIN));

        ShopMenuJpaEntity entity = ShopMenuJpaEntity.from(menu);

        assertThat(field(entity, "url")).isEqualTo("/settings/menus");
        assertThat(entity.toDomain().getUrl()).isEqualTo("/settings/menus");
    }
}

package com.greenlink.shop.infrastructure.init;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ShopDataInitializerTest {

    private FakeMenuRepository repository;
    private ShopDataInitializer initializer;

    @BeforeEach
    void setUp() {
        repository = new FakeMenuRepository();
        initializer = new ShopDataInitializer(repository);
    }

    private long countUrl(String url) {
        return repository.findAll().stream().filter(m -> url.equals(m.getUrl())).count();
    }

    private ShopMenu byUrl(String url) {
        return repository.findAll().stream().filter(m -> url.equals(m.getUrl())).findFirst().orElseThrow();
    }

    private ShopMenu legacyTopMenu(String name, String url, int order) {
        return repository.save(ShopMenu.create(name, url, "icon", order, EnumSet.of(ShopRole.SUPER_ADMIN)));
    }

    @Test
    void 빈_DB에는_기본_메뉴를_시드하고_필수_메뉴가_중복되지_않는다() {
        initializer.run(null);

        assertThat(countUrl("/settings/menus")).isEqualTo(1);
        assertThat(countUrl("/settings/companies")).isEqualTo(1);
        assertThat(repository.findAll().stream().filter(m -> m.isGroup() && "설정".equals(m.getName()))).hasSize(1);
    }

    @Test
    void 설정_메뉴가_없는_기존_DB에는_그룹과_하위_메뉴를_슈퍼관리자_전용으로_추가한다() {
        legacyTopMenu("대시보드", "/dashboard", 1);
        legacyTopMenu("브랜드 관리", "/brands", 6);

        initializer.run(null);

        ShopMenu group = repository.findAll().stream().filter(ShopMenu::isGroup).findFirst().orElseThrow();
        assertThat(group.getName()).isEqualTo("설정");
        assertThat(group.getParentId()).isNull();
        assertThat(group.getSortOrder()).isEqualTo(7);
        assertThat(group.getRoles()).isEmpty();

        ShopMenu menus = byUrl("/settings/menus");
        ShopMenu companies = byUrl("/settings/companies");
        assertThat(menus.getParentId()).isEqualTo(group.getId());
        assertThat(companies.getParentId()).isEqualTo(group.getId());
        assertThat(menus.getRoles()).containsExactly(ShopRole.SUPER_ADMIN);
        assertThat(companies.getRoles()).containsExactly(ShopRole.SUPER_ADMIN);
        assertThat(menus.getSortOrder()).isEqualTo(1);
        assertThat(companies.getSortOrder()).isEqualTo(2);
        assertThat(repository.findAll()).hasSize(5);
    }

    @Test
    void 기동을_반복해도_행이_늘지_않는다() {
        legacyTopMenu("대시보드", "/dashboard", 1);

        initializer.run(null);
        int afterFirst = repository.findAll().size();
        initializer.run(null);
        initializer.run(null);

        assertThat(repository.findAll()).hasSize(afterFirst);
    }

    @Test
    void 하나만_없으면_그_메뉴만_기존_그룹_아래에_추가한다() {
        legacyTopMenu("대시보드", "/dashboard", 1);
        ShopMenu group = repository.save(ShopMenu.create(null, "관리 도구", null, "settings", 2, Set.of()));
        repository.save(ShopMenu.create(group.getId(), "메뉴 관리", "/settings/menus", "menus", 1, EnumSet.of(ShopRole.SUPER_ADMIN)));

        initializer.run(null);

        assertThat(countUrl("/settings/menus")).isEqualTo(1);
        assertThat(byUrl("/settings/companies").getParentId()).isEqualTo(group.getId());
        assertThat(byUrl("/settings/companies").getSortOrder()).isEqualTo(2);
        assertThat(repository.findAll().stream().filter(ShopMenu::isGroup)).hasSize(1);
    }

    @Test
    void 필수_메뉴가_모두_있으면_이름이나_권한을_바꾼_것도_건드리지_않는다() {
        ShopMenu group = repository.save(ShopMenu.create(null, "설정", null, "settings", 1, Set.of()));
        repository.save(ShopMenu.create(group.getId(), "메뉴 편집", "/settings/menus", "menus", 1, EnumSet.of(ShopRole.SUPER_ADMIN, ShopRole.PARTNER_ADMIN)));
        repository.save(ShopMenu.create(group.getId(), "업체", "/settings/companies", "companies", 2, EnumSet.of(ShopRole.SUPER_ADMIN)));

        initializer.run(null);

        assertThat(repository.findAll()).hasSize(3);
        assertThat(byUrl("/settings/menus").getName()).isEqualTo("메뉴 편집");
        assertThat(byUrl("/settings/menus").getRoles()).containsExactlyInAnyOrder(ShopRole.SUPER_ADMIN, ShopRole.PARTNER_ADMIN);
    }

    @Test
    void 그룹_이름이_설정이면_하위_메뉴가_없어도_그_그룹을_재사용한다() {
        ShopMenu group = repository.save(ShopMenu.create(null, "설정", null, "settings", 3, Set.of()));

        initializer.run(null);

        assertThat(repository.findAll().stream().filter(ShopMenu::isGroup)).hasSize(1);
        assertThat(byUrl("/settings/menus").getParentId()).isEqualTo(group.getId());
        assertThat(byUrl("/settings/companies").getParentId()).isEqualTo(group.getId());
    }

    private static class FakeMenuRepository implements ShopMenuRepository {
        private final List<ShopMenu> store = new ArrayList<>();
        private long seq = 0;

        @Override public List<ShopMenu> findAll() { return List.copyOf(store); }
        @Override public Optional<ShopMenu> findById(Long id) { return store.stream().filter(m -> id.equals(m.getId())).findFirst(); }
        @Override public boolean existsByParentId(Long parentId) { return store.stream().anyMatch(m -> parentId.equals(m.getParentId())); }
        @Override public long count() { return store.size(); }

        @Override
        public ShopMenu save(ShopMenu menu) {
            ShopMenu saved = ShopMenu.of(menu.getId() != null ? menu.getId() : ++seq, menu.getParentId(), menu.getName(),
                menu.getUrl(), menu.getIcon(), menu.getSortOrder(), menu.getRoles());
            store.removeIf(m -> saved.getId().equals(m.getId()));
            store.add(saved);
            return saved;
        }

        @Override public List<ShopMenu> saveAll(List<ShopMenu> menus) { return menus.stream().map(this::save).toList(); }
        @Override public void deleteById(Long id) { store.removeIf(m -> id.equals(m.getId())); }
    }
}

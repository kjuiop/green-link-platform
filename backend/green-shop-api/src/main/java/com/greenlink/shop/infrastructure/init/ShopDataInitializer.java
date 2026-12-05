package com.greenlink.shop.infrastructure.init;

import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ShopDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ShopDataInitializer.class);

    private static final String SETTINGS_GROUP_NAME = "설정";
    private static final List<SettingsMenu> SETTINGS_MENUS = List.of(
        new SettingsMenu("메뉴 관리", "/settings/menus", "menus"),
        new SettingsMenu("업체 계정 관리", "/settings/companies", "companies"));

    private final ShopMenuRepository menuRepository;

    public ShopDataInitializer(ShopMenuRepository menuRepository) {
        this.menuRepository = menuRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (menuRepository.count() == 0) {
            seedDefaultMenus();
        }
        ensureSettingsMenus();
    }

    private void seedDefaultMenus() {
        Set<ShopRole> all = EnumSet.allOf(ShopRole.class);
        Set<ShopRole> managers = EnumSet.of(ShopRole.SUPER_ADMIN, ShopRole.PARTNER_ADMIN);
        Set<ShopRole> superOnly = EnumSet.of(ShopRole.SUPER_ADMIN);
        Set<ShopRole> partnerOnly = EnumSet.of(ShopRole.PARTNER_ADMIN);

        menuRepository.save(ShopMenu.create("대시보드", "/dashboard", "dashboard", 1, all));
        menuRepository.save(ShopMenu.create("주문 관리", "/orders", "orders", 2, all));
        menuRepository.save(ShopMenu.create("고객 관리", "/customers", "customers", 3, all));
        menuRepository.save(ShopMenu.create("상담 기록", "/conversations", "conversations", 4, all));
        menuRepository.save(ShopMenu.create("상품 관리", "/products", "products", 5, all));
        menuRepository.save(ShopMenu.create("온우림 상품 관리", "/onurim-products", "onurim-products", 6, managers));
        menuRepository.save(ShopMenu.create("AI 설정", "/ai-settings", "shop", 7, managers));
        menuRepository.save(ShopMenu.create("브랜드 관리", "/brands", "brands", 8, managers));
        menuRepository.save(ShopMenu.create("관리자 관리", "/admins", "admins", 9, partnerOnly));
        menuRepository.save(ShopMenu.create("온우림 이용 신청", "/onurim", "onurim", 10, partnerOnly));

        ShopMenu settings = menuRepository.save(ShopMenu.create(null, "설정", null, "settings", 11, Set.of()));
        Long groupId = settings.getId();
        menuRepository.save(ShopMenu.create(groupId, "메뉴 관리", "/settings/menus", "menus", 1, superOnly));
        menuRepository.save(ShopMenu.create(groupId, "업체 계정 관리", "/settings/companies", "companies", 2, superOnly));
        menuRepository.save(ShopMenu.create(groupId, "관리자 관리", "/admins", "admins", 3, superOnly));
        menuRepository.save(ShopMenu.create(groupId, "사이트 설정", "/settings/site", "site-settings", 4, superOnly));
        log.info("shop 기본 메뉴를 생성했습니다.");
    }

    /** 슈퍼관리자가 메뉴·업체 계정을 관리하려면 항상 있어야 하는 메뉴. url 기준으로 없는 것만 추가한다. */
    private void ensureSettingsMenus() {
        List<ShopMenu> menus = menuRepository.findAll();
        Set<String> urls = menus.stream().map(ShopMenu::getUrl).filter(Objects::nonNull).collect(Collectors.toSet());
        List<SettingsMenu> missing = SETTINGS_MENUS.stream().filter(m -> !urls.contains(m.url())).toList();
        if (missing.isEmpty()) {
            return;
        }

        Long existingGroupId = findSettingsGroupId(menus);
        Long groupId;
        int nextChildOrder;
        if (existingGroupId != null) {
            groupId = existingGroupId;
            nextChildOrder = menus.stream()
                .filter(m -> existingGroupId.equals(m.getParentId()))
                .mapToInt(ShopMenu::getSortOrder).max().orElse(0) + 1;
        } else {
            int nextTopOrder = menus.stream().filter(m -> m.getParentId() == null)
                .mapToInt(ShopMenu::getSortOrder).max().orElse(0) + 1;
            groupId = menuRepository.save(ShopMenu.create(null, SETTINGS_GROUP_NAME, null, "settings", nextTopOrder, Set.of())).getId();
            nextChildOrder = 1;
        }
        for (SettingsMenu m : missing) {
            menuRepository.save(ShopMenu.create(groupId, m.name(), m.url(), m.icon(), nextChildOrder++, EnumSet.of(ShopRole.SUPER_ADMIN)));
            log.info("shop 필수 메뉴를 추가했습니다: {}", m.url());
        }
    }

    private Long findSettingsGroupId(List<ShopMenu> menus) {
        Set<String> essentialUrls = SETTINGS_MENUS.stream().map(SettingsMenu::url).collect(Collectors.toSet());
        Set<Long> groupIds = menus.stream().filter(ShopMenu::isGroup).map(ShopMenu::getId).collect(Collectors.toSet());
        return menus.stream()
            .filter(m -> m.getUrl() != null && essentialUrls.contains(m.getUrl()) && groupIds.contains(m.getParentId()))
            .map(ShopMenu::getParentId)
            .findFirst()
            .or(() -> menus.stream()
                .filter(m -> m.isGroup() && m.getParentId() == null && SETTINGS_GROUP_NAME.equals(m.getName()))
                .map(ShopMenu::getId)
                .findFirst())
            .orElse(null);
    }

    private record SettingsMenu(String name, String url, String icon) {}
}

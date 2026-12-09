package com.greenlink.shopcore.application.menu.service;

import com.greenlink.shopcore.application.menu.dto.MenuCommand;
import com.greenlink.shopcore.application.menu.dto.MenuPlacement;
import com.greenlink.shopcore.application.menu.usecase.MenuManagementUseCase;
import com.greenlink.shopcore.domain.auth.ShopRole;
import com.greenlink.shopcore.domain.menu.model.MenuNode;
import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import com.greenlink.shopcore.application.menu.dto.ShopMenusChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class MenuManagementService implements MenuManagementUseCase {

    private final ShopMenuRepository menuRepository;
    private final ApplicationEventPublisher eventPublisher;

    public MenuManagementService(ShopMenuRepository menuRepository, ApplicationEventPublisher eventPublisher) {
        this.menuRepository = menuRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MenuNode> list() {
        return MenuNode.build(menuRepository.findAll(), null);
    }

    @Override
    public Long create(MenuCommand cmd) {
        ShopMenu menu = ShopMenu.create(cmd.parentId(), cmd.name(), cmd.url(), cmd.icon(),
            cmd.sortOrder() == null ? 0 : cmd.sortOrder(), cmd.roles(), cmd.apiPatterns());
        requireGroupParent(cmd.parentId());
        Long id = menuRepository.save(menu).getId();
        changed();
        return id;
    }

    @Override
    public void update(Long id, MenuCommand cmd) {
        ShopMenu current = find(id);
        ShopMenu next = current.withContent(cmd.name(), cmd.url(), cmd.icon(), cmd.roles(), cmd.apiPatterns());
        if (current.isProtected()
            && (!current.getUrl().equals(next.getUrl()) || !next.isVisibleTo(ShopRole.SUPER_ADMIN))) {
            throw new ShopBusinessException(ShopErrorCode.MENU_PROTECTED);
        }
        if (cmd.parentId() != null || cmd.sortOrder() != null) {
            Long parentId = cmd.parentId() != null ? cmd.parentId() : current.getParentId();
            int sortOrder = cmd.sortOrder() != null ? cmd.sortOrder() : current.getSortOrder();
            requirePlacement(next, parentId);
            next = next.withPlacement(parentId, sortOrder);
        }
        menuRepository.save(next);
        changed();
    }

    @Override
    public void delete(Long id) {
        ShopMenu menu = find(id);
        if (menu.isProtected()) {
            throw new ShopBusinessException(ShopErrorCode.MENU_PROTECTED);
        }
        if (menu.isGroup() && menuRepository.existsByParentId(id)) {
            throw new ShopBusinessException(ShopErrorCode.MENU_HAS_CHILDREN);
        }
        menuRepository.deleteById(id);
        changed();
    }

    @Override
    public void reorder(List<MenuPlacement> placements) {
        if (placements == null || placements.isEmpty()) {
            return;
        }
        Map<Long, ShopMenu> byId = new HashMap<>();
        menuRepository.findAll().forEach(m -> byId.put(m.getId(), m));

        List<ShopMenu> updated = new ArrayList<>();
        for (MenuPlacement p : placements) {
            ShopMenu menu = byId.get(p.id());
            if (menu == null) {
                throw new ShopBusinessException(ShopErrorCode.MENU_NOT_FOUND);
            }
            requirePlacement(menu, p.parentId(), byId);
            updated.add(menu.withPlacement(p.parentId(), p.sortOrder()));
        }
        menuRepository.saveAll(updated);
        changed();
    }

    /** 커밋 뒤 API 권한 캐시가 다시 읽도록 알린다. */
    private void changed() {
        eventPublisher.publishEvent(new ShopMenusChangedEvent());
    }

    private ShopMenu find(Long id) {
        return menuRepository.findById(id)
            .orElseThrow(() -> new ShopBusinessException(ShopErrorCode.MENU_NOT_FOUND));
    }

    private void requireGroupParent(Long parentId) {
        if (parentId == null) {
            return;
        }
        ShopMenu parent = find(parentId);
        if (!parent.isGroup()) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
    }

    private void requirePlacement(ShopMenu menu, Long parentId) {
        if (parentId != null && parentId.equals(menu.getId())) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        if (parentId != null && menu.isGroup()) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
        requireGroupParent(parentId);
    }

    private void requirePlacement(ShopMenu menu, Long parentId, Map<Long, ShopMenu> byId) {
        if (parentId == null) {
            return;
        }
        ShopMenu parent = byId.get(parentId);
        if (parent == null) {
            throw new ShopBusinessException(ShopErrorCode.MENU_NOT_FOUND);
        }
        if (menu.isGroup() || !parent.isGroup() || parentId.equals(menu.getId())) {
            throw new ShopBusinessException(ShopErrorCode.MENU_INVALID);
        }
    }
}

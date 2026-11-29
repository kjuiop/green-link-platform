package com.greenlink.shopcore.application.menu.usecase;

import com.greenlink.shopcore.application.menu.dto.MenuCommand;
import com.greenlink.shopcore.application.menu.dto.MenuPlacement;
import com.greenlink.shopcore.domain.menu.model.MenuNode;

import java.util.List;

public interface MenuManagementUseCase {
    List<MenuNode> list();
    Long create(MenuCommand command);
    void update(Long id, MenuCommand command);
    void delete(Long id);
    void reorder(List<MenuPlacement> placements);
}

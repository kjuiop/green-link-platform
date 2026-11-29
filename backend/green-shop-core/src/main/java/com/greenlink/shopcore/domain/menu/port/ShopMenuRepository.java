package com.greenlink.shopcore.domain.menu.port;

import com.greenlink.shopcore.domain.menu.model.ShopMenu;

import java.util.List;
import java.util.Optional;

public interface ShopMenuRepository {
    List<ShopMenu> findAll();
    Optional<ShopMenu> findById(Long id);
    boolean existsByParentId(Long parentId);
    long count();
    ShopMenu save(ShopMenu menu);
    List<ShopMenu> saveAll(List<ShopMenu> menus);
    void deleteById(Long id);
}

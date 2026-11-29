package com.greenlink.shop.adapter.out.persistence.menu;

import com.greenlink.shopcore.domain.menu.model.ShopMenu;
import com.greenlink.shopcore.domain.menu.port.ShopMenuRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
class ShopMenuPersistenceAdapter implements ShopMenuRepository {

    private final ShopMenuJpaRepository jpaRepository;

    ShopMenuPersistenceAdapter(ShopMenuJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<ShopMenu> findAll() {
        return jpaRepository.findAll().stream().map(ShopMenuJpaEntity::toDomain).toList();
    }

    @Override
    public Optional<ShopMenu> findById(Long id) {
        return jpaRepository.findById(id).map(ShopMenuJpaEntity::toDomain);
    }

    @Override
    public boolean existsByParentId(Long parentId) {
        return jpaRepository.existsByParentId(parentId);
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    @Override
    public ShopMenu save(ShopMenu menu) {
        return jpaRepository.save(ShopMenuJpaEntity.from(menu)).toDomain();
    }

    @Override
    public List<ShopMenu> saveAll(List<ShopMenu> menus) {
        return jpaRepository.saveAll(menus.stream().map(ShopMenuJpaEntity::from).toList()).stream()
            .map(ShopMenuJpaEntity::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        jpaRepository.deleteById(id);
    }
}

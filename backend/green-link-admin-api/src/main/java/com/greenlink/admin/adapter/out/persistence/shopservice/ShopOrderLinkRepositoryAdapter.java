package com.greenlink.admin.adapter.out.persistence.shopservice;

import com.greenlink.core.domain.shopservice.model.ShopOrderLink;
import com.greenlink.core.domain.shopservice.port.ShopOrderLinkRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ShopOrderLinkRepositoryAdapter implements ShopOrderLinkRepository {

    private final ShopOrderLinkJpaRepository jpaRepository;

    public ShopOrderLinkRepositoryAdapter(ShopOrderLinkJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<ShopOrderLink> findByExternalRef(String externalRef) {
        return jpaRepository.findByExternalRef(externalRef).map(ShopOrderLinkJpaEntity::toDomain);
    }

    @Override
    public ShopOrderLink saveAndFlush(ShopOrderLink link) {
        return jpaRepository.saveAndFlush(ShopOrderLinkJpaEntity.from(link)).toDomain();
    }
}

package com.greenlink.shop.adapter.out.persistence.sitesetting;

import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

interface SiteSettingJpaRepository extends JpaRepository<SiteSettingJpaEntity, Long> {
    Optional<SiteSettingJpaEntity> findBySettingKey(SiteSettingKey key);
    void deleteBySettingKey(SiteSettingKey key);
}

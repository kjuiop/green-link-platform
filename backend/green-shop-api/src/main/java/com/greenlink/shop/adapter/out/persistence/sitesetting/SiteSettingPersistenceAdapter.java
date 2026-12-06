package com.greenlink.shop.adapter.out.persistence.sitesetting;

import com.greenlink.shopcore.domain.sitesetting.model.SiteSetting;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import com.greenlink.shopcore.domain.sitesetting.port.SiteSettingRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
class SiteSettingPersistenceAdapter implements SiteSettingRepository {

    private final SiteSettingJpaRepository jpaRepository;

    SiteSettingPersistenceAdapter(SiteSettingJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SiteSetting> findAll() {
        return jpaRepository.findAll().stream().map(SiteSettingJpaEntity::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SiteSetting> findByKey(SiteSettingKey key) {
        return jpaRepository.findBySettingKey(key).map(SiteSettingJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public SiteSetting upsert(SiteSetting setting) {
        SiteSettingJpaEntity entity = jpaRepository.findBySettingKey(setting.key())
            .map(e -> {
                e.apply(setting);
                return e;
            })
            .orElseGet(() -> SiteSettingJpaEntity.from(setting));
        return jpaRepository.save(entity).toDomain();
    }

    @Override
    @Transactional
    public void deleteByKey(SiteSettingKey key) {
        jpaRepository.deleteBySettingKey(key);
    }
}

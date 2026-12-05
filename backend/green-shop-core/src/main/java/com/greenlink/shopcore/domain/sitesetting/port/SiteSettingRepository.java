package com.greenlink.shopcore.domain.sitesetting.port;

import com.greenlink.shopcore.domain.sitesetting.model.SiteSetting;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;

import java.util.List;
import java.util.Optional;

public interface SiteSettingRepository {
    List<SiteSetting> findAll();
    Optional<SiteSetting> findByKey(SiteSettingKey key);
    /** 같은 키가 있으면 덮어쓴다. */
    SiteSetting upsert(SiteSetting setting);
    void deleteByKey(SiteSettingKey key);
}

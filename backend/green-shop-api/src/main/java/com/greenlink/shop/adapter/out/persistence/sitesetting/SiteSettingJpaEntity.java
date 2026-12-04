package com.greenlink.shop.adapter.out.persistence.sitesetting;

import com.greenlink.shopcore.domain.sitesetting.model.SiteSetting;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_site_settings",
    uniqueConstraints = @UniqueConstraint(name = "uk_shop_site_settings_key", columnNames = "setting_key"))
public class SiteSettingJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Enumerated(EnumType.STRING)
    @Column(name = "setting_key", nullable = false, length = 60)
    private SiteSettingKey settingKey;

    /** secret 항목이면 암호문, 아니면 평문 */
    @Column(name = "setting_value", nullable = false, columnDefinition = "TEXT")
    private String settingValue;

    @Column(name = "value_last4", length = 4)
    private String valueLast4;

    @Column(name = "updated_by_admin_id")
    private Long updatedByAdminId;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected SiteSettingJpaEntity() {}

    static SiteSettingJpaEntity from(SiteSetting s) {
        SiteSettingJpaEntity e = new SiteSettingJpaEntity();
        e.settingKey = s.key();
        e.apply(s);
        return e;
    }

    void apply(SiteSetting s) {
        this.settingValue = s.value();
        this.valueLast4 = s.last4();
        this.updatedByAdminId = s.updatedBy();
        this.updatedAt = s.updatedAt();
    }

    SiteSetting toDomain() {
        return new SiteSetting(settingKey, settingValue, valueLast4, updatedByAdminId, updatedAt);
    }
}

package com.greenlink.shop.adapter.in.web.dto;

import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingItem;

import java.time.LocalDateTime;

/** 비밀 항목은 preview 에 끝 4자리만 담는다. */
public record SiteSettingResponse(String key, String provider, String label, String usage, boolean secret,
                                  boolean testable, boolean set, String preview, LocalDateTime updatedAt) {

    public static SiteSettingResponse from(SiteSettingItem item) {
        var k = item.key();
        return new SiteSettingResponse(k.name(), k.provider(), k.label(), k.usage(), k.secret(), k.testable(),
            item.set(), item.preview(), item.updatedAt());
    }
}

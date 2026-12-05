package com.greenlink.shopcore.application.sitesetting.dto;

import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;

import java.time.LocalDateTime;

/** 화면용 항목. preview 는 secret 이면 끝 4자리, 아니면 값 그대로. 원문 비밀 값은 담지 않는다. */
public record SiteSettingItem(SiteSettingKey key, boolean set, String preview, LocalDateTime updatedAt) {
}

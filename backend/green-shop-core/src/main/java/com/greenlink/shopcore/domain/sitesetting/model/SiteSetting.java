package com.greenlink.shopcore.domain.sitesetting.model;

import java.time.LocalDateTime;

/**
 * 저장된 사이트 설정 한 건. value 는 secret 항목이면 암호문, 아니면 평문. last4 는 secret 항목의 화면 표시용.
 */
public record SiteSetting(SiteSettingKey key, String value, String last4, Long updatedBy, LocalDateTime updatedAt) {
}

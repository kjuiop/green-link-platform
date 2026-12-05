package com.greenlink.shopcore.application.sitesetting.usecase;

import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;

import java.util.Optional;

/** 다른 기능이 설정 값을 읽을 때 쓴다(권한 확인 없음, 서버 내부 전용). 복호화된 값, 미설정·복호화 실패면 비어 있음. */
public interface SiteSettingQuery {
    Optional<String> value(SiteSettingKey key);
}

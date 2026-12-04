package com.greenlink.shopcore.application.sitesetting.usecase;

import com.greenlink.shopcore.application.common.ManagementActor;
import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingItem;
import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult;

import java.util.List;

/** 슈퍼관리자 전용 사이트 설정 관리. */
public interface SiteSettingUseCase {
    /** 정의된 모든 항목(미설정 포함). */
    List<SiteSettingItem> list(ManagementActor actor);
    /** 빈 값이면 삭제. */
    SiteSettingItem put(ManagementActor actor, String key, String value);
    SiteSettingTestResult test(ManagementActor actor, String key);
}

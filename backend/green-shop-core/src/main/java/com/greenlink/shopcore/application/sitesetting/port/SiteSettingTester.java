package com.greenlink.shopcore.application.sitesetting.port;

import com.greenlink.shopcore.application.sitesetting.dto.SiteSettingTestResult;
import com.greenlink.shopcore.domain.sitesetting.model.SiteSettingKey;

/** testable 항목의 [연결 확인]. 값(복호화된 원문)으로 외부 API 를 한 번 불러 결과만 알려 준다. 예외를 던지지 않는다. */
public interface SiteSettingTester {
    SiteSettingKey key();
    SiteSettingTestResult test(String value);
}

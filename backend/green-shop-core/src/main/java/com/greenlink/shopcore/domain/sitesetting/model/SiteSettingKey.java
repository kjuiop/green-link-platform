package com.greenlink.shopcore.domain.sitesetting.model;

import java.util.Optional;

/**
 * 사이트 설정에 넣을 수 있는 항목. 화면은 이 목록대로 입력칸을 그린다.
 * 새 키는 여기에 한 줄 추가하고, 그 값을 쓰는 코드에서 SiteSettingQuery 로 읽는다.
 */
public enum SiteSettingKey {

    KAKAO_REST_API_KEY("카카오", "REST API 키", "wreath 장소 검색(장소 이름 → 주소)·카카오 로그인", true, true),
    KAKAO_CLIENT_SECRET("카카오", "Client Secret", "wreath 카카오 로그인(카카오 콘솔 > 보안)", true, false);

    private final String provider;
    private final String label;
    private final String usage;
    private final boolean secret;
    private final boolean testable;

    SiteSettingKey(String provider, String label, String usage, boolean secret, boolean testable) {
        this.provider = provider;
        this.label = label;
        this.usage = usage;
        this.secret = secret;
        this.testable = testable;
    }

    public String provider() { return provider; }
    public String label() { return label; }
    public String usage() { return usage; }
    /** true 면 암호화해 저장하고 화면에는 끝 4자리만 보여 준다. */
    public boolean secret() { return secret; }
    /** true 면 [연결 확인]을 제공한다(SiteSettingTester 구현 필요). */
    public boolean testable() { return testable; }

    public static Optional<SiteSettingKey> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        for (SiteSettingKey key : values()) {
            if (key.name().equals(value.trim())) {
                return Optional.of(key);
            }
        }
        return Optional.empty();
    }
}
